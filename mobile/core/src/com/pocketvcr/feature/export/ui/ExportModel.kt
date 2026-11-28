package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.Placement
import com.pocketvcr.core.domain.config.ReadDisplay
import com.pocketvcr.core.domain.config.Shown
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.config.item
import com.pocketvcr.core.domain.config.shown
import com.pocketvcr.core.domain.export.ExportPreview
import com.pocketvcr.core.domain.export.ExportQuality
import com.pocketvcr.core.domain.export.ExportRequest
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.export.PlanExport
import com.pocketvcr.core.domain.export.PreviewExport
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.membership.allows
import com.pocketvcr.core.domain.membership.watermarked
import com.pocketvcr.core.domain.review.ReviewPrompter
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.platform.files.Destination
import com.pocketvcr.core.platform.files.SaveResult
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** A save is reading the finished file, which must stay until it reports, and the screen may be left meanwhile. */
private enum class SaveStage { None, Saving, LeftWhileSaving }

/** Where a saved copy is one the user kept. Nothing says what a share or a browser's download became. */
private val KeptDestinations = setOf(Destination.Gallery, Destination.File)

/**
 * Exports one tape (screens.md section 9). The export itself belongs to [ExportSession], and
 * what is offered before it starts to [PlanExport] and [PreviewExport]: this holds the choices.
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class ExportModel(
  private val repository: TapeRepository,
  private val settings: SettingsRepository,
  private val session: ExportSession,
  private val membership: MembershipRepository,
  private val plan: PlanExport,
  private val previews: PreviewExport,
  private val readDisplay: ReadDisplay,
  private val reviews: ReviewPrompter,
) : UiStateViewModel<ExportModel.State, ExportModel.Event>(
    State(standing = membership.standing.value, storeOpen = membership.storeOpen),
  ) {
  private var opened: TapeId? = null
  private var estimating: Job? = null
  private var previewing: Job? = null
  private var saving = SaveStage.None

  /** The parts the offered qualities, the estimate and the previews were made for. */
  private var laidOut: List<TapePart>? = null

  /** Whether a part is ready is not what a copy is made of, and a copy made for the export itself must not redo the estimate. */
  private fun asLaid(part: TapePart) = part.copy(ready = true)

  init {
    session.state.mergeState { state, export ->
      state.copy(export = export, confirmCancel = state.confirmCancel && export is ExportState.Running)
    }
    viewModelScope.launch { membership.standing.collect(::follow) }
    viewModelScope.launch {
      session.state.collect { if (it is ExportState.Failed) reviews.holdOffThisSession() }
    }
    viewModelScope.launch {
      // The offer goes when the customer joins, and follows a new document and the store's prices. The
      // clock is read again when a copy is done, as the screen may have been open since before a promo began.
      val done = session.state.map { it is ExportState.Finished }.distinctUntilChanged()
      readDisplay(done).collect { reading ->
        val offer = reading?.store?.shown(Placement.CopyReady, reading.facts)
        updateState { it.copy(offer = offer, prices = reading?.facts?.prices) }
      }
    }
  }

  /**
   * The standing can change while the screen is open, by a purchase from the members-only sheet.
   * The locks follow it, the quality that was wanted is taken, and the previews are made again
   * with or without the watermark.
   */
  private fun follow(standing: Standing) {
    val before = state.value
    if (before.standing == standing) return
    // Asking for a rating just after a purchase reads as pushy.
    reviews.holdOffThisSession()
    val quality =
      before.wanted?.takeIf { it in before.choosable && standing.allows(it) }
        ?: before.quality.takeIf(standing::allows)
        ?: before.offered.lastOrNull(standing::allows)
        ?: before.quality
    updateState { it.copy(standing = standing, quality = quality, wanted = null) }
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
   * Takes the tape as it is now ([stored]), settled for a copy. When the videos that would be in a
   * copy are not the ones the choices were made for, the qualities, the estimate and the previews
   * are made again.
   */
  private suspend fun settle(
    stored: Tape,
    asked: ExportQuality?,
  ) {
    val (tape, missing) = plan.settle(stored)
    updateState { it.copy(tape = tape, missing = missing) }
    val included = tape.parts.filter { it.id !in missing }
    if (included.map(::asLaid) == laidOut) return
    val first = laidOut == null
    laidOut = included.map(::asLaid)
    val offered = plan.qualities(tape, included)
    updateState {
      val kept = (asked ?: it.quality.takeIf { !first })?.takeIf { quality -> quality in offered }
      it.copy(offered = offered, quality = kept ?: offered.lastOrNull(it.standing::allows) ?: offered.last())
    }
    estimate()
    renderPreviews()
  }

  /** Every choice is rendered when the screen opens, so the preview follows the choice at once. */
  private fun renderPreviews() {
    val tape = state.value.tape ?: return
    val look = state.value.look ?: return
    val included = state.value.included
    previewing?.cancel()
    updateState { it.copy(previews = emptyMap(), plainPreview = null) }
    previewing =
      viewModelScope.launch {
        val first = state.value.text
        val texts = (listOf(first) + TextChoice.entries.filter { it != first }).map { it.toOnScreenText(tape) }
        previews.previews(tape, included, look, texts, state.value.standing.watermarked).collect { preview ->
          when (preview) {
            is ExportPreview.Framed -> {
              updateState { it.copy(previews = it.previews + (preview.text.toChoice() to preview.image)) }
            }
            is ExportPreview.Plain -> {
              updateState { it.copy(plainPreview = preview.image) }
            }
          }
        }
      }
  }

  /** The label can be changed until the copy is started, because the file is written under the tape's name. */
  fun rename() {
    val tape = state.value.tape ?: return
    if (state.value.step is Step.Options) emit(Event.Rename(tape.id))
  }

  fun askCancel() = updateState { it.copy(confirmCancel = true) }

  fun dismissCancel() = updateState { it.copy(confirmCancel = false) }

  fun confirmCancel() = session.cancel()

  fun save() {
    saving = SaveStage.Saving
  }

  fun saved(
    destination: Destination,
    result: SaveResult,
  ) {
    val left = saving == SaveStage.LeftWhileSaving
    saving = SaveStage.None
    if (result == SaveResult.Saved && destination in KeptDestinations) reviews.onCopySaved()
    emit(Event.Saved(destination, result))
    if (left) session.discard()
  }

  /**
   * Leaving mid-export only leaves: the export goes on. A save may still be reading the file
   * then, so it is discarded when that save reports, or by the next export or the launch sweep.
   */
  fun back() {
    if (state.value.step.holdsAFile) {
      if (saving == SaveStage.Saving) saving = SaveStage.LeftWhileSaving else session.discard()
    }
    reviews.onExportClosed()
    emit(Event.Close)
  }

  fun setQuality(quality: ExportQuality) {
    if (quality !in state.value.choosable) return
    if (quality in state.value.locked) {
      updateState { it.copy(wanted = quality) }
      emit(Event.OpenGate(Gate.Quality))
      return
    }
    updateState { it.copy(quality = quality, wanted = null) }
    estimate()
  }

  fun askAboutWatermark() {
    if (state.value.askAboutWatermark) emit(Event.OpenGate(Gate.Watermark))
  }

  fun openOffer() {
    if (state.value.step !is Step.Done) return
    state.value.offer?.let { emit(Event.OpenOffer(it.target)) }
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
    val look = state.look ?: return null
    return plan.request(tape, state.included, look, state.quality, state.onScreenText(tape), state.standing.watermarked)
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
        plan.estimate(tape, included, look, state.quality, state.onScreenText(tape)).collect { estimate ->
          updateState { it.copy(laid = estimate.laid, estimate = estimate.bytes, freeBytes = estimate.freeBytes) }
        }
      }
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
      /** The offered qualities that are the card's, which are shown and cannot be chosen. Empty where the store is closed. */
      val locked: Set<ExportQuality>,
      /**
       * A guest's copy has the watermark and the store sells the card that takes it off, so the
       * options say so. Where the store is closed the row is left out, and the copy still has it.
       */
      val askAboutWatermark: Boolean,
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
      /** Null when the store shows nothing here, which is always where it is closed. */
      val offer: CopyOffer? = null,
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
    /** The quality a guest tapped and could not have, which is selected if they then get the card. */
    val wanted: ExportQuality? = null,
    /** What the done step offers, null for nothing. */
    val offer: Shown? = null,
    /** The prices the store last gave, for the offer's tag. */
    val prices: StorePrices? = null,
    /** Whether anything is sold here. Where nothing is (web, desktop, a build with no store key), no paid option is shown. */
    val storeOpen: Boolean = true,
  ) {
    /** The videos a copy would hold: all but those that are gone. One not ready is made ready by the copy itself. */
    val included: List<TapePart>
      get() = tape?.parts?.filter { it.id !in missing }.orEmpty()

    private val contents: Contents?
      get() =
        tape?.parts?.takeIf { it.size > 1 }?.let { all ->
          Contents(included.size, all.size, (laid ?: included).runtime())
        }

    private val copyOffer: CopyOffer?
      get() =
        offer?.let { shown ->
          CopyOffer(shown.target, shown.target.item?.let { prices?.get(it) }, standing.isMember)
        }

    /**
     * The qualities shown: every offered one where the store is open, the card's among them locked;
     * where it is closed, only those this standing allows, since the card cannot be had.
     */
    val choosable: List<ExportQuality>
      get() = if (storeOpen) offered else offered.filter(standing::allows).ifEmpty { offered.take(1) }

    val locked: Set<ExportQuality>
      get() = choosable.filterNotTo(mutableSetOf(), standing::allows)

    val askAboutWatermark: Boolean
      get() = storeOpen && standing.watermarked

    val step: Step
      get() {
        val mine = tape?.id
        val choices = Choices(quality, text, estimate)
        return when {
          export is ExportState.Running && export.tape == mine -> {
            Step.Progress(export.fraction, export.remaining, confirmCancel, export.waiting, choices)
          }
          export is ExportState.Finished && export.tape == mine -> {
            Step.Done(export.output, export.name, choices.copy(bytes = export.bytes ?: estimate), copyOffer)
          }
          export is ExportState.Failed && export.tape == mine -> {
            Step.Failed(export.error)
          }
          else -> {
            Step.Options(
              quality = quality,
              shape = look?.shape ?: PictureShape.Original,
              offered = choosable,
              locked = locked,
              askAboutWatermark = askAboutWatermark,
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

    data class OpenOffer(
      val target: StoreTarget,
    ) : Event
  }
}
