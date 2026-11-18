package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportRequest
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportSources
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.export.PartSource
import com.pocketvcr.core.domain.export.exportSource
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.allows
import com.pocketvcr.core.domain.membership.watermarked
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.SettleFrame
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.copyRule
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.platform.files.Destination
import com.pocketvcr.core.platform.files.FreeSpace
import com.pocketvcr.core.platform.files.SaveResult
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.media.ExportPreviewer
import com.pocketvcr.core.platform.media.ExportQuality
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.media.TapeExporter
import com.pocketvcr.core.platform.media.Thumbnail
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoThumbnailer
import com.pocketvcr.core.platform.media.labelMoment
import com.pocketvcr.core.platform.media.tapeLabelMoment
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** The preview is small on every screen, so it is rendered at the height of a label picture's slot. */
private const val PreviewHeightPx = 360

/** Exports one tape (screens.md section 9). The export itself belongs to [ExportSession]. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class ExportModel(
  private val repository: TapeRepository,
  private val settings: SettingsRepository,
  private val exporter: TapeExporter,
  private val freeSpace: FreeSpace,
  private val session: ExportSession,
  private val previewer: ExportPreviewer,
  private val thumbnailer: VideoThumbnailer,
  private val membership: MembershipRepository,
  private val access: VideoAccess,
  private val sources: ExportSources,
  private val settleFrame: SettleFrame,
) : UiStateViewModel<ExportModel.State, ExportModel.Event>(State(standing = membership.standing.value)) {
  private var opened: TapeId? = null
  private var estimating: Job? = null
  private var previewing: Job? = null

  /** The quality a guest tapped and could not have, which is selected if they then get the card. */
  private var wanted: ExportQuality? = null
  private var saving = false
  private var left = false
  private val previews = mutableListOf<Thumbnail>()

  /** The parts the offered qualities, the estimate and the previews were made for. */
  private var laidOut: List<TapePart>? = null

  /** Whether a part is ready is not what a copy is made of, and a copy made for the export itself must not redo the estimate. */
  private fun asLaid(part: TapePart) = part.copy(ready = true)

  init {
    session.state.mergeState { state, export ->
      state.copy(export = export, confirmCancel = state.confirmCancel && export is ExportState.Running)
    }
    viewModelScope.launch { membership.standing.collect(::follow) }
  }

  /**
   * The standing can change while the screen is open, by a purchase from the members-only sheet.
   * The locks follow it, the quality that was wanted is taken, and the previews are made again
   * with or without the watermark.
   */
  private fun follow(standing: Standing) {
    val before = state.value
    if (before.standing == standing) return
    val quality =
      wanted?.takeIf { it in before.offered && standing.allows(it) }
        ?: before.quality.takeIf(standing::allows)
        ?: before.offered.lastOrNull(standing::allows)
        ?: before.quality
    wanted = null
    updateState { it.copy(standing = standing, quality = quality) }
    if (before.tape == null) return
    if (quality != before.quality) estimate()
    if (standing.watermarked != before.standing.watermarked) renderPreviews()
  }

  fun open(id: TapeId) {
    if (opened == id) return
    opened = id
    viewModelScope.launch {
      val tapes = repository.tape(id)
      val tape = tapes.first()
      if (tape == null) {
        emit(Event.Close)
        return@launch
      }
      val look = tape.look ?: settings.settings.value.defaultLook()
      val asked = session.request?.takeIf { it.tape == id && session.state.value != ExportState.Idle }
      updateState { it.copy(look = look, text = asked?.text?.toChoice() ?: it.text) }
      settle(tape, asked?.quality)
      // The label maker renames the tape while this screen is under it.
      tapes.filterNotNull().collect { latest -> settle(latest, asked = null) }
    }
  }

  /**
   * Takes the tape as it is now ([stored]), in the shape of its first video when its frame was
   * still provisional, since the qualities, the previews and the copy are all cut to the
   * frame. When the videos that would be in a copy are not the ones the choices were made for, the
   * qualities, the estimate and the previews are made again.
   */
  private suspend fun settle(
    stored: Tape,
    asked: ExportQuality?,
  ) {
    val tape = settleFrame(stored)
    val gone = access.missing(tape.parts.map { it.video })
    val missing = tape.parts.filter { it.video in gone }.mapTo(mutableSetOf()) { it.id }
    updateState { it.copy(tape = tape, missing = missing) }
    val included = tape.parts.filter { it.id !in missing }
    if (included.map(::asLaid) == laidOut) return
    val first = laidOut == null
    laidOut = included.map(::asLaid)
    val offered = offeredQualities(tape, included)
    updateState {
      val kept = (asked ?: it.quality.takeIf { !first })?.takeIf { quality -> quality in offered }
      it.copy(offered = offered, quality = kept ?: offered.lastOrNull(it.standing::allows) ?: offered.last())
    }
    estimate()
    renderPreviews()
  }

  private fun renderPreviews() {
    val tape = state.value.tape ?: return
    val look = state.value.look ?: return
    val included = state.value.included
    previewing?.cancel()
    updateState { it.copy(previews = emptyMap(), plainPreview = null) }
    previews.forEach(Thumbnail::close)
    previews.clear()
    previewing = viewModelScope.launch { preview(tape, included, look, state.value.standing.watermarked) }
  }

  /** Every choice is rendered when the screen opens, so the preview follows the choice at once. */
  private suspend fun preview(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    watermark: Boolean,
  ) {
    val first = state.value.text
    val part = included.firstOrNull() ?: return
    val laid = sources.found(included, tape.exportSource())
    (listOf(first) + TextChoice.entries.filter { it != first }).forEach { choice ->
      val outcome =
        previewer.frame(
          laid,
          tape.frame,
          tape.exportSource(),
          look,
          choice.toOnScreenText(tape),
          watermark,
          part.tapeLabelMoment,
          PreviewHeightPx,
        )
      if (outcome is ThumbnailOutcome.Made) {
        previews += outcome.thumbnail
        updateState { it.copy(previews = it.previews + (choice to outcome.thumbnail.image)) }
      } else if (state.value.plainPreview == null) {
        plainPreview(part)
      }
    }
  }

  /** The video's thumbnail stands in for a frame that cannot be rendered. It has no look and no text. */
  private suspend fun plainPreview(part: TapePart) {
    val outcome = thumbnailer.thumbnail(part.video, part.labelMoment, PreviewHeightPx)
    if (outcome is ThumbnailOutcome.Made) {
      previews += outcome.thumbnail
      updateState { it.copy(plainPreview = outcome.thumbnail.image) }
    }
  }

  override fun onCleared() {
    previews.forEach(Thumbnail::close)
    previews.clear()
  }

  /** The label can be changed until the copy is started, because the file is written under the tape's name. */
  fun rename() {
    val tape = state.value.tape ?: return
    if (state.value.step is Step.Options) emit(Event.Rename(tape.id))
  }

  fun askCancel() = updateState { it.copy(confirmCancel = true) }

  fun dismissCancel() = updateState { it.copy(confirmCancel = false) }

  fun confirmCancel() = session.cancel()

  /** A save is under way, so the file must stay until it reports. */
  fun save() {
    saving = true
  }

  fun saved(
    destination: Destination,
    result: SaveResult,
  ) {
    saving = false
    emit(Event.Saved(destination, result))
    if (left) session.discard()
  }

  /**
   * Leaving mid-export only leaves: the export goes on. A save may still be reading the file
   * then, so it is discarded when that save reports, or by the next export or the launch sweep.
   */
  fun back() {
    if (state.value.step.holdsAFile) {
      if (saving) left = true else session.discard()
    }
    emit(Event.Close)
  }

  fun setQuality(quality: ExportQuality) {
    if (quality !in state.value.offered) return
    if (quality in state.value.locked) {
      wanted = quality
      emit(Event.OpenGate(Gate.Quality))
      return
    }
    wanted = null
    updateState { it.copy(quality = quality) }
    estimate()
  }

  fun askAboutWatermark() {
    if (state.value.standing.watermarked) emit(Event.OpenGate(Gate.Watermark))
  }

  fun setText(text: TextChoice) {
    updateState { it.copy(text = text) }
    estimate()
  }

  fun start() {
    if ((state.value.step as? Step.Options)?.canStart != true) return
    viewModelScope.launch { request()?.let(session::start) }
  }

  fun retry() {
    viewModelScope.launch {
      val request = request()
      if (request == null) {
        session.discard()
        return@launch
      }
      session.discard()
      session.start(request)
    }
  }

  /** The videos that are gone are read again now, so one deleted while the screen was open is left out. */
  private suspend fun request(): ExportRequest? {
    state.value.tape?.let { settle(it, asked = null) }
    val state = state.value
    val tape = state.tape ?: return null
    val parts = state.included.takeIf { it.isNotEmpty() } ?: return null
    return ExportRequest(
      tape = tape.id,
      name = exportFileName(tape),
      date = tape.shotAt,
      parts = parts.toList(),
      frame = tape.frame,
      source = tape.exportSource(),
      look = state.look ?: return null,
      quality = state.quality,
      text = state.onScreenText(tape),
      watermark = state.standing.watermarked,
    )
  }

  private fun estimate() {
    val state = state.value
    val tape = state.tape ?: return
    val look = state.look ?: return
    val included = state.included
    estimating?.cancel()
    updateState { it.copy(estimate = null, freeBytes = null, laid = null) }
    if (included.isEmpty()) return
    estimating =
      viewModelScope.launch {
        val laid = sources.found(included, tape.exportSource())
        updateState { it.copy(laid = laid.map { played -> played.part }) }
        val bytes =
          exporter.estimate(
            laid,
            tape.frame,
            tape.exportSource(),
            look,
            state.quality,
            state.onScreenText(tape),
          )
        updateState { it.copy(estimate = bytes, freeBytes = freeSpace.bytes()) }
      }
  }

  /** The qualities up to the height of the tape's frame. All of them when that cannot be told. */
  private suspend fun offeredQualities(
    tape: Tape,
    included: List<TapePart>,
  ): List<ExportQuality> {
    val look = tape.look ?: settings.settings.value.defaultLook()
    val height =
      included
        .takeIf { it.isNotEmpty() }
        ?.let { exporter.frameHeight(sources.found(it, tape.exportSource()), tape.frame, tape.exportSource(), look) }
        ?: return ExportQuality.entries
    return ExportQuality.entries.filter { it.heightPx <= height }.ifEmpty { listOf(ExportQuality.entries.first()) }
  }

  private fun State.onScreenText(tape: Tape): OnScreenText = text.toOnScreenText(tape)

  private fun TextChoice.toOnScreenText(tape: Tape): OnScreenText =
    when (this) {
      TextChoice.Off -> OnScreenText.Off
      TextChoice.PlayAndCounter -> OnScreenText.PlayAndCounter
      TextChoice.DateStamp -> OnScreenText.DateStamp(tape.undatedStamp())
    }

  private fun OnScreenText.toChoice(): TextChoice =
    when (this) {
      OnScreenText.Off -> TextChoice.Off
      OnScreenText.PlayAndCounter -> TextChoice.PlayAndCounter
      is OnScreenText.DateStamp -> TextChoice.DateStamp
    }

  @Immutable
  internal sealed interface Step {
    val holdsAFile: Boolean
      get() = false

    data class Options(
      val quality: ExportQuality,
      val shape: PictureShape,
      val offered: List<ExportQuality>,
      /** The offered qualities that are the card's, which are shown and cannot be chosen. */
      val locked: Set<ExportQuality>,
      /** A guest's copy has the watermark, which the options say. */
      val watermarked: Boolean,
      val text: TextChoice,
      /** The copy's picture with [text] on it, or the video's thumbnail when that cannot be rendered. Null until one arrives. */
      val preview: ImageBitmap?,
      val estimateBytes: Long?,
      /** Null when the estimate or the free space is not known. */
      val enoughSpace: Boolean?,
      val anotherTapeExporting: Boolean,
      /** What a tape of several has in it, null for a tape of one, which looks as it always did. */
      val contents: Contents? = null,
      /** Every video is gone, so there is nothing to copy. */
      val allGone: Boolean = false,
    ) : Step {
      val canStart: Boolean
        get() = !anotherTapeExporting && enoughSpace != false && !allGone
    }

    data class Progress(
      val fraction: Float,
      val remaining: Duration?,
      val confirmCancel: Boolean,
      /** The copy is held back by videos being made ready and has not begun. */
      val waiting: Boolean = false,
      val choices: Choices,
    ) : Step

    data class Done(
      val output: VideoRef,
      val name: String,
      val choices: Choices,
    ) : Step {
      override val holdsAFile: Boolean = true
    }

    data class Failed(
      val error: MediaError,
    ) : Step {
      override val holdsAFile: Boolean = true
    }
  }

  @Immutable
  internal data class State(
    /** Null until it is loaded. */
    val tape: Tape? = null,
    /** The tape's look, or the default for a tape that has none. */
    val look: VhsLook? = null,
    val offered: List<ExportQuality> = emptyList(),
    val quality: ExportQuality = ExportQuality.P1080,
    val text: TextChoice = TextChoice.Off,
    val previews: Map<TextChoice, ImageBitmap> = emptyMap(),
    val plainPreview: ImageBitmap? = null,
    val estimate: Long? = null,
    val freeBytes: Long? = null,
    val export: ExportState = ExportState.Idle,
    val confirmCancel: Boolean = false,
    val standing: Standing = Standing(),
    /** The videos of [tape] that are gone from this phone. */
    val missing: Set<PartId> = emptySet(),
    /** [included] as the estimate laid them, each fitted to its video as it is now. Null until it has. */
    val laid: List<TapePart>? = null,
  ) {
    /** The videos a copy would hold: all but those that are gone. One not ready is made ready by the copy itself. */
    val included: List<TapePart>
      get() = tape?.parts?.filter { it.id !in missing }.orEmpty()

    private val contents: Contents?
      get() =
        tape?.parts?.takeIf { it.size > 1 }?.let { all ->
          Contents(included.size, all.size, (laid ?: included).runtime())
        }

    val locked: Set<ExportQuality>
      get() = offered.filterNotTo(mutableSetOf(), standing::allows)

    val step: Step
      get() {
        val mine = tape?.id
        val choices = Choices(quality, text, estimate)
        return when {
          export is ExportState.Running && export.tape == mine -> {
            Step.Progress(export.fraction, export.remaining, confirmCancel, export.waiting, choices)
          }
          export is ExportState.Finished && export.tape == mine -> {
            Step.Done(export.output, export.name, choices.copy(bytes = export.bytes ?: estimate))
          }
          export is ExportState.Failed && export.tape == mine -> {
            Step.Failed(export.error)
          }
          else -> {
            Step.Options(
              quality = quality,
              shape = look?.shape ?: PictureShape.Original,
              offered = offered,
              locked = locked,
              watermarked = standing.watermarked,
              text = text,
              preview = previews[text] ?: plainPreview,
              estimateBytes = estimate,
              enoughSpace = if (estimate != null && freeBytes != null) estimate <= freeBytes else null,
              anotherTapeExporting = export is ExportState.Running,
              contents = contents,
              allGone = tape != null && tape.parts.all { it.id in missing },
            )
          }
        }
      }
  }

  internal sealed interface Event {
    data object Close : Event

    data class Rename(
      val tape: TapeId,
    ) : Event

    data class Saved(
      val destination: Destination,
      val result: SaveResult,
    ) : Event

    data class OpenGate(
      val gate: Gate,
    ) : Event
  }
}
