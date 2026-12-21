package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.ReadDisplay
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.PlanExport
import com.pocketvcr.core.domain.export.PreviewExport
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.review.ReviewPrompter
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.config.Placement
import com.pocketvcr.core.model.config.PlacementShown
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.config.shown
import com.pocketvcr.core.model.export.ClockField
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.ExportRequest
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.core.model.export.step
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.membership.allows
import com.pocketvcr.core.model.membership.allowsOwnText
import com.pocketvcr.core.model.membership.watermarked
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.export.SaveDestination
import com.pocketvcr.core.platform.export.SaveOutcome
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerFactory
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@AssistedInject
internal class ExportModel(
  @Assisted tape: TapeId,
  private val repository: TapeRepository,
  private val settings: SettingsRepository,
  private val session: ExportSession,
  private val membership: MembershipRepository,
  private val plan: PlanExport,
  previews: PreviewExport,
  players: TapePlayerFactory,
  private val readDisplay: ReadDisplay,
  private val reviews: ReviewPrompter,
  private val analytics: Analytics,
  private val gates: GateRequests,
  private val appScope: CoroutineScope,
) : UiStateViewModel<ExportModel.State, ExportModel.Event>(
    State(standing = membership.standing.value, storeOpen = membership.storeOpen),
  ) {
  private var promoCounted: PromoId? = null
  private val optionsPreview = ExportOptionsPreview(plan, previews, viewModelScope, state, ::updateState)
  private val previewPlayer =
    ExportPreviewPlayer(previews, players, viewModelScope, state, ::updateState) { emit(Event.PreviewFailed) }
  private val ownEditor = ExportOwnText(settings, appScope, optionsPreview, state, ::updateState)
  private val saving = ExportSaving(session, reviews, analytics, state, ::updateState, ::emit)

  /**
   * Shows the preview while it plays.
   */
  val picture: TapePlayer
    get() = previewPlayer.player

  private var laidOut: List<TapePart>? = null
  private var shaping: Job? = null

  // Whether [shaping] is a shape's: its qualities, estimate and previews are all still to be read.
  private var reshaping = false

  // The quality the customer picked, which a shape that cannot offer it does not make them lose.
  private var chosenQuality: ExportQuality? = null

  // Whether a part is ready is not what a copy is made of, and a copy made for the export itself must not redo the estimate.
  private fun asLaid(part: TapePart) = part.copy(ready = true)

  init {
    session.state.mergeState { state, export ->
      state.copy(
        export = export,
        confirmCancel = state.confirmCancel && export is ExportState.Running,
        // The quality on the options can change under a copy, by a join or a refund, and is the default on a reopen.
        madeAt = if (export == ExportState.Idle) null else session.request?.quality ?: state.madeAt,
        madeWithLeader = if (export == ExportState.Idle) false else session.request?.leader ?: state.madeWithLeader,
      )
    }
    // A copy reads the videos, so the preview lets go of them however the copy was started.
    viewModelScope.launch { session.state.collect { if (it is ExportState.Running) previewPlayer.release() } }
    viewModelScope.launch { membership.standing.collect(::follow) }
    viewModelScope.launch {
      // The offer goes when the customer joins, and follows a new document and the store's prices. The
      // clock is read again when a copy is done, as the screen may have been open since before a promo began.
      val done = session.state.map { it is ExportState.Finished }.distinctUntilChanged()
      readDisplay(done.map {}).collect { reading ->
        val offer = reading?.store?.shown(Placement.CopyReady, reading.facts)
        updateState { it.copy(offer = offer, prices = reading?.facts?.prices) }
      }
    }
    open(tape)
  }

  /**
   * The standing can change while the screen is open, by a purchase from the members-only sheet.
   * The locks follow it, the quality that was wanted is taken and kept as the customer's pick, and
   * the previews are made again with or without the watermark.
   */
  private fun follow(standing: Standing) {
    val before = state.value
    if (before.standing == standing) return
    val taken = before.wanted.quality?.takeIf { it in before.choosable && standing.allows(it) }
    // A shape picked later asks for the chosen quality again, and without this it would fall back to the default.
    if (taken != null) chosenQuality = taken
    // A refund takes the pick with it, or the next shape would bring a locked quality back for a guest.
    if (chosenQuality?.let(standing::allows) == false) chosenQuality = null
    val quality =
      taken
        ?: before.quality.takeIf(standing::allows)
        ?: before.offered.defaultFor(standing)
        ?: before.quality
    val text =
      when {
        before.wanted.ownText && standing.allowsOwnText -> TextChoice.Own
        before.text == TextChoice.Own && !standing.allowsOwnText -> TextChoice.Off
        else -> before.text
      }
    updateState { it.copy(standing = standing, quality = quality, text = text, wanted = Wanted()) }
    if (before.tape == null) return
    if (quality != before.quality || text != before.text) optionsPreview.estimate()
    if (standing.watermarked != before.standing.watermarked) {
      previewPlayer.stop()
      optionsPreview.renderPreviews()
    }
  }

  private fun open(id: TapeId) {
    viewModelScope.launch {
      val tapes = repository.tape(id)
      val tape = tapes.first()
      if (tape == null) {
        emit(Event.Close)
        return@launch
      }
      val look = tape.look ?: settings.settings.value.defaultLook()
      val asked = session.request?.takeIf { it.tape == id && session.state.value != ExportState.Idle }
      // The defaults stand in until the stored settings are read, and the switch may have been turned off.
      val stored = settings.stored()
      val leader = asked?.leader ?: stored.tapeLeader
      val own = (asked?.text as? OnScreenText.Own)?.text ?: stored.ownText
      ownEditor.opened(own)
      updateState {
        it.copy(
          look = look,
          shape = asked?.look?.shape ?: it.shape,
          hiss = asked?.look?.tapeHiss ?: it.hiss,
          text = asked?.text?.toChoice() ?: it.text,
          leader = leader,
          ownText = own.orStartOf(tape),
        )
      }
      settle(tape, asked?.quality)
      // The label maker renames the tape while this screen is under it.
      tapes.filterNotNull().collect { latest -> settle(latest, asked = null) }
    }
  }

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
    offer(tape, included) { asked ?: it.quality.takeIf { !first } }
    previewPlayer.stop()
    optionsPreview.estimate()
    optionsPreview.renderPreviews()
  }

  // The qualities stop at the height of the copy's frame, which the picked shape cuts, so they are read with it.
  private suspend fun offer(
    tape: Tape,
    included: List<TapePart>,
    wanted: (State) -> ExportQuality?,
  ) {
    val offered = plan.qualities(tape.copy(look = state.value.copyLook), included, state.value.leader)
    updateState {
      val kept = wanted(it)?.takeIf { quality -> quality in offered && it.standing.allows(quality) }
      it.copy(offered = offered, quality = kept ?: offered.defaultFor(it.standing) ?: offered.last())
    }
  }

  /**
   * The file is written under the tape's name, so the label can be changed only until the copy is started.
   */
  fun rename() {
    val tape = state.value.tape ?: return
    if (state.value.step !is ExportStep.Options) return
    previewPlayer.stop()
    emit(Event.Rename(tape.id))
  }

  fun askCancel() = updateState { it.copy(confirmCancel = true) }

  fun dismissCancel() = updateState { it.copy(confirmCancel = false) }

  fun confirmCancel() = session.cancel()

  fun save(destination: SaveDestination) = saving.save(destination)

  fun saved(
    destination: SaveDestination,
    result: SaveOutcome,
  ) = saving.saved(destination, result)

  fun back() = saving.back()

  fun setQuality(quality: ExportQuality) {
    if (quality !in state.value.choosable) return
    if (quality in state.value.locked) {
      updateState { it.copy(wanted = it.wanted.copy(quality = quality)) }
      gates.request(Gate.Quality)
      return
    }
    chosenQuality = quality
    updateState { it.copy(quality = quality, wanted = it.wanted.copy(quality = null)) }
    optionsPreview.estimate()
  }

  /**
   * Cuts this copy to [shape]. The tape keeps its own look: a copy made tall for a story does not turn the tape.
   */
  fun setShape(shape: PictureShape) {
    val before = state.value
    val tape = before.tape ?: return
    if (before.step !is ExportStep.Options || shape == before.copyLook?.shape) return
    updateState { it.copy(shape = shape) }
    reshape(tape, before.included)
  }

  // A pick made before the last one's qualities are read takes its place, so they are never those of an older shape.
  private fun reshape(
    tape: Tape,
    included: List<TapePart>,
  ) {
    shaping?.cancel()
    reshaping = true
    // The renders of the old shape read the whole clip for pictures that will not be shown.
    optionsPreview.stopRenders()
    shaping =
      viewModelScope.launch {
        // The quality that was chosen comes back when a shape offers it again, and with none chosen the default does.
        offer(tape, included) { chosenQuality }
        optionsPreview.estimate()
        optionsPreview.renderPreviews()
        previewPlayer.restart()
        reshaping = false
      }
  }

  fun askAboutWatermark() {
    if (state.value.askAboutWatermark) gates.request(Gate.Watermark)
  }

  fun offerInView() {
    val promo = state.value.promoted ?: return
    if (promo == promoCounted) return
    promoCounted = promo
    analytics.track(AnalyticsEvent.PromoShown(promo.value, Placement.CopyReady.key))
  }

  fun openOffer() {
    if (state.value.step !is ExportStep.Done) return
    val offer = state.value.offer ?: return
    if (offer is PlacementShown.Promoted) {
      analytics.track(
        AnalyticsEvent.PromoTapped(offer.promo.value, Placement.CopyReady.key),
      )
    }
    analytics.track(AnalyticsEvent.StoreOpened(StoreDoor.DoneOffer))
    emit(Event.OpenOffer(offer.target))
  }

  fun setText(text: TextChoice) {
    val before = state.value
    if (text !in before.texts) return
    if (text in before.lockedTexts) {
      updateState { it.copy(wanted = it.wanted.copy(ownText = true)) }
      gates.request(Gate.Text)
      return
    }
    updateState { it.copy(text = text, wanted = it.wanted.copy(ownText = false)) }
    optionsPreview.releaseReplaced()
    optionsPreview.estimate()
    previewPlayer.restart()
  }

  // An edit to the own text stops the preview, which would otherwise play the text as it was.
  fun setOwnTitle(title: String) {
    previewPlayer.stop()
    ownEditor.setTitle(title)
  }

  fun stepOwnClock(
    field: ClockField,
    by: Int,
  ) {
    previewPlayer.stop()
    ownEditor.stepClock(field, by)
  }

  fun setOwnShowsDate(on: Boolean) {
    previewPlayer.stop()
    ownEditor.setShowsDate(on)
  }

  // Another tape's copy is reading videos, and the preview would take decoders from it.
  fun togglePreview() {
    val step = state.value.step
    if (step is ExportStep.Options && !step.anotherTapeExporting) previewPlayer.toggle()
  }

  fun background() = previewPlayer.stop()

  /** Remembers the switch for the next copy. The qualities are read again, as the 4K check composes the leader too. */
  fun setLeader(on: Boolean) {
    val before = state.value
    val tape = before.tape ?: return
    if (before.step !is ExportStep.Options || on == before.leader) return
    updateState { it.copy(leader = on) }
    viewModelScope.launch { settings.update { it.copy(tapeLeader = on) } }
    // A shape picked a moment ago is read again with the switch, previews and all.
    if (reshaping) return reshape(tape, before.included)
    optionsPreview.estimate()
    previewPlayer.restart()
    shaping?.cancel()
    shaping =
      viewModelScope.launch {
        val quality = state.value.quality
        offer(tape, before.included) { chosenQuality ?: it.quality }
        if (state.value.quality != quality) optionsPreview.estimate()
      }
  }

  /**
   * Switches the tape hiss on this copy only: neither the tape nor the settings keep it. The size and the qualities
   * do not change, so only the preview starts again.
   */
  fun setHiss(on: Boolean) {
    val before = state.value
    if (before.step !is ExportStep.Options || on == before.copyLook?.tapeHiss) return
    updateState { it.copy(hiss = on) }
    previewPlayer.restart()
  }

  fun start() {
    if ((state.value.step as? ExportStep.Options)?.canStart != true) return
    // A new copy of the same name takes the last one's place, and is not in the gallery.
    updateState { it.copy(savedOutput = null) }
    previewPlayer.release()
    viewModelScope.launch { request()?.let(session::start) }
  }

  fun retry() {
    updateState { it.copy(savedOutput = null) }
    previewPlayer.release()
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

  // The videos that are gone are read again now, so one deleted while the screen was open is left out.
  private suspend fun request(): ExportRequest? {
    state.value.tape?.let { settle(it, asked = null) }
    val state = state.value
    val tape = state.tape ?: return null
    val look = state.copyLook ?: return null
    return plan.request(
      tape,
      state.included,
      look,
      state.quality,
      state.onScreenText(tape),
      state.standing.watermarked,
      state.leader,
    )
  }

  // A customer who is not a member never gets own text, whatever the screen holds, as the watermark is decided here.
  private fun State.onScreenText(tape: Tape): OnScreenText =
    if (text == TextChoice.Own && (!standing.allowsOwnText || ownText.drawsNothing)) {
      OnScreenText.Off
    } else {
      text.toOnScreenText(tape, ownText)
    }

  val drawnPictures: DrawnPictures
    get() = optionsPreview.drawn

  override fun onCleared() {
    previewPlayer.close()
    optionsPreview.close()
  }

  @Immutable
  internal data class State(
    val tape: Tape? = null,
    val look: VhsLook? = null,
    /**
     * The shape picked for this copy. Null until one is, and the tape's look decides.
     */
    val shape: PictureShape? = null,
    val offered: List<ExportQuality> = emptyList(),
    val quality: ExportQuality = ExportQuality.P1080,
    val text: TextChoice = TextChoice.Off,
    /**
     * The title and date for [TextChoice.Own], as last set. The date is filled in once the tape is read.
     */
    val ownText: OwnText = OwnText(),
    /** The switch: as stored, or as a running copy was asked for. Sent only where the format has a leader. */
    val leader: Boolean = false,
    /**
     * The tape hiss switched for this copy. Null until it is, and the tape's look decides.
     */
    val hiss: Boolean? = null,
    val previews: Map<TextChoice, ImageBitmap> = emptyMap(),
    val plainPreview: ImageBitmap? = null,
    /**
     * Counts the changes to the pictures, so the screen can say which of them it has shown.
     */
    val pictureRound: Int = 0,
    /**
     * Whether the preview is playing the copy in place of its still picture.
     */
    val previewPlaying: Boolean = false,
    /**
     * Whether the playing copy has shown a picture, so the still over it can go.
     */
    val previewShown: Boolean = false,
    val estimate: Long? = null,
    val freeBytes: Long? = null,
    val export: ExportState = ExportState.Idle,
    val confirmCancel: Boolean = false,
    val standing: Standing = Standing(),
    val missing: Set<PartId> = emptySet(),
    /**
     * The [included] parts as the estimate laid them, each fitted to its video as it is now. Null until it has.
     */
    val laid: List<TapePart>? = null,
    val wanted: Wanted = Wanted(),
    /**
     * The quality the running or finished copy was asked for. Null with no copy.
     */
    val madeAt: ExportQuality? = null,
    /** Whether the running or finished copy was asked for with the leader. */
    val madeWithLeader: Boolean = false,
    val offer: PlacementShown? = null,
    val prices: StorePrices? = null,
    /**
     * Whether anything is sold here. Where nothing is (web, desktop, a build with no store key), no paid option is
     * shown.
     */
    val storeOpen: Boolean = true,
    /**
     * The copy that is in the gallery. A copy made after it is another file, and is not.
     */
    val savedOutput: VideoRef? = null,
  )

  internal sealed interface Event {
    data object Close : Event

    data object PreviewFailed : Event

    data class Rename(
      val tape: TapeId,
    ) : Event

    data class Save(
      val output: VideoRef,
      val name: String,
      val destination: SaveDestination,
    ) : Event

    data class Saved(
      val destination: SaveDestination,
      val result: SaveOutcome,
    ) : Event

    data class OpenOffer(
      val target: StoreTarget,
    ) : Event
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(tape: TapeId): ExportModel
  }
}
