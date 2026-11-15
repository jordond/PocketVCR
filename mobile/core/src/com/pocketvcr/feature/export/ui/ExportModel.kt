package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportRequest
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.allows
import com.pocketvcr.core.domain.membership.watermarked
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.Destination
import com.pocketvcr.core.platform.files.FreeSpace
import com.pocketvcr.core.platform.files.SaveResult
import com.pocketvcr.core.platform.media.ExportPreviewer
import com.pocketvcr.core.platform.media.ExportQuality
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.TapeExporter
import com.pocketvcr.core.platform.media.Thumbnail
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.VideoThumbnailer
import com.pocketvcr.core.platform.media.labelMoment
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

/** The on-screen text choices of an export. */
internal enum class TextChoice { Off, PlayAndCounter, DateStamp }

/** The preview is small on every screen, so it is rendered at the height of a label picture's slot. */
private const val PreviewHeightPx = 360

/** Exports one tape (screens.md section 9). The export itself belongs to [ExportSession]. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class ExportModel(
  private val repository: TapeRepository,
  private val prober: VideoProber,
  private val settings: SettingsRepository,
  private val exporter: TapeExporter,
  private val freeSpace: FreeSpace,
  private val session: ExportSession,
  private val previewer: ExportPreviewer,
  private val thumbnailer: VideoThumbnailer,
  private val membership: MembershipRepository,
) : UiStateViewModel<ExportModel.State, ExportModel.Event>(State(standing = membership.standing.value)) {
  private var opened: TapeId? = null
  private var estimating: Job? = null
  private var previewing: Job? = null

  /** The quality a guest tapped and could not have, which is selected if they then get the card. */
  private var wanted: ExportQuality? = null
  private var saving = false
  private var left = false
  private val previews = mutableListOf<Thumbnail>()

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
      val offered = offeredQualities(prober.probe(tape.video))
      val look = tape.look ?: settings.settings.value.defaultLook()
      val asked = session.request?.takeIf { it.tape == id && session.state.value != ExportState.Idle }
      updateState {
        it.copy(
          tape = tape,
          look = look,
          offered = offered,
          quality = asked?.quality ?: offered.lastOrNull(it.standing::allows) ?: offered.last(),
          text = asked?.text?.toChoice() ?: it.text,
        )
      }
      estimate()
      renderPreviews()
      // The label maker renames the tape while this screen is under it.
      tapes.filterNotNull().collect { latest -> updateState { it.copy(tape = latest) } }
    }
  }

  private fun renderPreviews() {
    val tape = state.value.tape ?: return
    val look = state.value.look ?: return
    previewing?.cancel()
    updateState { it.copy(previews = emptyMap(), plainPreview = null) }
    previews.forEach(Thumbnail::close)
    previews.clear()
    previewing = viewModelScope.launch { preview(tape, look, state.value.standing.watermarked) }
  }

  /** Every choice is rendered when the screen opens, so the preview follows the choice at once. */
  private suspend fun preview(
    tape: Tape,
    look: VhsLook,
    watermark: Boolean,
  ) {
    val first = state.value.text
    (listOf(first) + TextChoice.entries.filter { it != first }).forEach { choice ->
      val outcome =
        previewer.frame(tape.video, look, choice.toOnScreenText(tape), watermark, tape.labelMoment, PreviewHeightPx)
      if (outcome is ThumbnailOutcome.Made) {
        previews += outcome.thumbnail
        updateState { it.copy(previews = it.previews + (choice to outcome.thumbnail.image)) }
      } else if (state.value.plainPreview == null) {
        plainPreview(tape)
      }
    }
  }

  /** The video's thumbnail stands in for a frame that cannot be rendered. It has no look and no text. */
  private suspend fun plainPreview(tape: Tape) {
    val outcome = thumbnailer.thumbnail(tape.video, tape.labelMoment, PreviewHeightPx)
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
    request()?.let(session::start)
  }

  fun retry() {
    val request = request() ?: return
    session.discard()
    session.start(request)
  }

  private fun request(): ExportRequest? {
    val state = state.value
    val tape = state.tape ?: return null
    return ExportRequest(
      tape = tape.id,
      name = exportFileName(tape),
      video = tape.video,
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
    estimating?.cancel()
    updateState { it.copy(estimate = null, freeBytes = null) }
    estimating =
      viewModelScope.launch {
        val bytes = exporter.estimate(tape.video, look, state.quality, state.onScreenText(tape))
        updateState { it.copy(estimate = bytes, freeBytes = freeSpace.bytes()) }
      }
  }

  private fun offeredQualities(outcome: ProbeOutcome): List<ExportQuality> {
    val sourceHeight = (outcome as? ProbeOutcome.Playable)?.info?.displaySize?.height ?: return ExportQuality.entries
    return ExportQuality.entries.filter { it.heightPx <= sourceHeight }.ifEmpty {
      listOf(
        ExportQuality.entries.first(),
      )
    }
  }

  private fun State.onScreenText(tape: Tape): OnScreenText = text.toOnScreenText(tape)

  private fun TextChoice.toOnScreenText(tape: Tape): OnScreenText =
    when (this) {
      TextChoice.Off -> OnScreenText.Off
      TextChoice.PlayAndCounter -> OnScreenText.PlayAndCounter
      TextChoice.DateStamp -> OnScreenText.DateStamp(tape.shotAt)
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
    ) : Step {
      val canStart: Boolean
        get() = !anotherTapeExporting && enoughSpace != false
    }

    data class Progress(
      val fraction: Float,
      val remaining: Duration?,
      val confirmCancel: Boolean,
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

  /** What the copy was asked for, which the progress and done steps list. */
  @Immutable
  internal data class Choices(
    val quality: ExportQuality,
    val text: TextChoice,
    val estimateBytes: Long?,
  )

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
  ) {
    val locked: Set<ExportQuality>
      get() = offered.filterNotTo(mutableSetOf(), standing::allows)

    val step: Step
      get() {
        val mine = tape?.id
        val choices = Choices(quality, text, estimate)
        return when {
          export is ExportState.Running && export.tape == mine -> {
            Step.Progress(export.fraction, export.remaining, confirmCancel, choices)
          }
          export is ExportState.Finished && export.tape == mine -> {
            Step.Done(export.output, export.name, choices)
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
