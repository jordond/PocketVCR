package app.bekindrewind.feature.deck.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckSessionFactory
import app.bekindrewind.core.domain.deck.DeckState
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.export.ExportSession
import app.bekindrewind.core.domain.export.ExportState
import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.SeedSource
import app.bekindrewind.core.domain.look.TapeSound
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.settings.SettingsRepository
import app.bekindrewind.core.domain.tape.Sleeve
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.TapeRepository
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.core.platform.media.TapePlayer
import app.bekindrewind.core.platform.media.VideoProber
import app.bekindrewind.ui.components.TransportButton
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Plays one tape on the deck, the one given to [insert]. It owns the deck session, so the player outlives recomposition and
 * a configuration change, and it only ever drives the deck: the player is handed to the screen
 * for its picture and nothing else.
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class PlayerModel(
  private val prober: VideoProber,
  sessions: DeckSessionFactory,
  private val settings: SettingsRepository,
  private val repository: TapeRepository,
  private val appScope: CoroutineScope,
  private val seeds: SeedSource,
  private val exports: ExportSession,
) : UiStateViewModel<PlayerModel.State, PlayerModel.Event>(State(look = settings.settings.value.defaultLook())) {
  private val session = sessions.open(viewModelScope)
  private val deck = session.deck
  private var video: VideoRef? = null
  private var inserted = false
  private var tapeId: TapeId? = null
  private var played = false
  private var unsavedLook: VhsLook? = null
  private var saveTimer: Job? = null
  private var saving: Job? = null
  private var osdTimer: Job? = null
  private var controlsTimer: Job? = null
  private var trackingTimer: Job? = null
  private var backgroundTimer: Job? = null
  private var hold: SearchHold? = null
  private var leaving = false
  private var closed = false

  val picture: TapePlayer
    get() = session.picture

  init {
    exports.state.mergeState { state, export ->
      state.copy(export = export as? ExportState.Running)
    }
    deck.state.mergeState { state, deck ->
      state.copy(
        transport = deck.transport,
        counter = deck.counter.inWholeSeconds.seconds,
        pending = deck.pending,
        searchRate = deck.searchRate,
        settling = deck.settling,
        rewindReminder = deck.restsAtTheEnd && !settings.settings.value.autoRewind,
      )
    }
    viewModelScope.launch {
      deck.state
        .map { it.transport }
        .distinctUntilChanged()
        .collect(::onTransport)
    }
    viewModelScope.launch {
      deck.events.collect { event ->
        if (event is DeckEvent.Failed) updateState { it.copy(failed = true) }
      }
    }
  }

  /**
   * Puts the tape [id] in the deck. The screen asks again each time it returns, and only the first
   * counts. A tape that is no longer on the shelf sends the player back to it.
   */
  fun insert(id: TapeId) {
    if (inserted) return
    inserted = true
    viewModelScope.launch {
      val tape = repository.tape(id).first()
      if (tape == null) {
        leave()
        return@launch
      }
      tapeId = id
      val look = tape.look ?: settings.settings.value.defaultLook(seed = seeds.next())
      if (tape.look == null) save(id, look)
      updateState { it.copy(look = look, name = tape.name, madeAt = tape.shotAt, sleeve = tape.sleeve) }
      video = tape.video
      load(tape.video)
      // The look is the Model's from here on, so a later emission only renames the tape.
      repository.tape(id).collect { current ->
        if (current != null) updateState { it.copy(name = current.name, sleeve = current.sleeve) }
      }
    }
  }

  fun press(button: TransportButton) {
    showControls()
    when (button) {
      TransportButton.Play -> deck.play()
      TransportButton.Pause -> deck.pause()
      TransportButton.Stop -> deck.stop()
      TransportButton.FastForward -> deck.fastForward()
      TransportButton.Rewind -> deck.rewind()
    }
  }

  /**
   * A held rewind or fast forward searches at the faster speed. A hold that began the search ends
   * it when let go, and a hold on a search that was already running drops back to its speed. The
   * deck keeps a hold or a release that follows a press, so both are sent at once.
   */
  fun hold(
    button: TransportButton,
    held: Boolean,
  ) {
    showControls()
    if (held) {
      val searching = deck.state.value.transport == button.search
      hold = SearchHold(beganSearch = !searching)
      if (!searching) press(button)
      deck.holdSearch(true)
      return
    }
    val ended = hold ?: return
    hold = null
    if (ended.beganSearch) deck.releaseSearch() else deck.holdSearch(false)
  }

  fun retry() {
    updateState { it.copy(failed = false) }
    val video = video ?: return
    if (deck.state.value.transport == Transport.Empty) load(video) else deck.play()
  }

  /** The picture controls are not offered in fullscreen, where there is no room beside the picture. */
  fun pictureControls(open: Boolean) {
    updateState { it.copy(pictureControls = open && !it.fullscreen) }
  }

  fun setWear(wear: Float) {
    changeLook { it.copy(wear = wear.coerceIn(0f, 1f)) }
  }

  /** The on-screen display names the tape speed, so it comes back to show the new one. */
  fun setTapeSpeed(speed: TapeSpeed) {
    if (changeLook { it.copy(tapeSpeed = speed) }) showOsd(deck.state.value.transport)
  }

  /**
   * The control settles on centre when it is let go close to it, because centre is the one clean
   * place. While it moves, the on-screen display shows where it is.
   */
  fun setTracking(tracking: Float) {
    val held = tracking.coerceIn(-1f, 1f)
    changeLook { it.copy(tracking = if (abs(held) < TrackingCentre) VhsLook.CenteredTracking else held) }
    trackingTimer?.cancel()
    updateState { it.copy(trackingShown = true) }
    trackingTimer =
      viewModelScope.launch {
        delay(TrackingHold)
        updateState { it.copy(trackingShown = false) }
      }
  }

  fun setShape(shape: PictureShape) {
    changeLook { it.copy(shape = shape) }
  }

  fun setSound(sound: TapeSound) {
    changeLook { it.copy(sound = sound) }
  }

  fun setTvGlass(on: Boolean) {
    changeLook { it.copy(tvGlass = on) }
  }

  /**
   * Back to the look a new tape starts with, which settings decide. The seed stays, so the tape
   * keeps its own noise.
   */
  fun resetLook() {
    changeLook { settings.settings.value.defaultLook(seed = it.seed) }
  }

  fun fullscreen(on: Boolean) {
    updateState { it.copy(fullscreen = on, pictureControls = it.pictureControls && !on) }
    showControls()
  }

  /** The fullscreen controls come back on any input and leave when there has been none. */
  fun showControls() {
    controlsTimer?.cancel()
    updateState { it.copy(controlsVisible = true) }
    if (!state.value.fullscreen) return
    controlsTimer =
      viewModelScope.launch {
        delay(ControlsHold)
        if (hold == null) updateState { it.copy(controlsVisible = false) }
      }
  }

  /** Back leaves fullscreen first, and ejects from the television. */
  fun back() {
    if (state.value.fullscreen) fullscreen(false) else eject()
  }

  /**
   * The screen stopped. If it has not started again shortly, the app is in the background and the
   * deck pauses, so it comes back paused and not stopped. Turning the display also stops the
   * screen, for a moment, and that must not pause the tape.
   */
  fun background() {
    backgroundTimer?.cancel()
    backgroundTimer =
      viewModelScope.launch {
        delay(BackgroundGrace)
        val transport = deck.state.value.transport
        if (transport == Transport.Playing || transport.searching) deck.pause()
      }
  }

  /**
   * Leaving for another screen does not stop the lifecycle, so nothing else pauses the deck. It
   * stays paused on return. The look is saved first, because the screen reads it from the tape.
   */
  fun rename() {
    val id = tapeId ?: return
    leaveFor(Event.OpenLabelMaker(id))
  }

  fun export() {
    val id = tapeId ?: return
    leaveFor(Event.OpenExport(id))
  }

  /** The progress tag leads to the tape that is exporting, which need not be this one. */
  fun exportProgress() {
    val running = state.value.export ?: return export()
    leaveFor(Event.OpenExport(running.tape))
  }

  private fun leaveFor(event: Event) {
    val transport = deck.state.value.transport
    if (transport == Transport.Playing || transport.searching) deck.pause()
    flushLook()
    viewModelScope.launch {
      saving?.join()
      emit(event)
    }
  }

  fun foreground() {
    backgroundTimer?.cancel()
  }

  fun eject() {
    if (leaving) return
    leaving = true
    val rewound = deck.state.value.counter == Duration.ZERO
    flushLook()
    tapeId?.let { id -> appScope.launch { repository.markEjected(id, rewound) } }
    viewModelScope.launch {
      deck.eject()
      close()
      emit(Event.Ejected)
    }
  }

  override fun onCleared() {
    flushLook()
    close()
  }

  private fun leave() {
    if (leaving) return
    leaving = true
    close()
    emit(Event.Ejected)
  }

  private fun save(
    id: TapeId,
    look: VhsLook,
  ) {
    val before = saving
    saving =
      appScope.launch {
        before?.join()
        repository.setLook(id, look)
      }
  }

  private fun flushLook() {
    saveTimer?.cancel()
    val look = unsavedLook ?: return
    unsavedLook = null
    tapeId?.let { save(it, look) }
  }

  private fun load(video: VideoRef) {
    viewModelScope.launch {
      val info = (prober.probe(video) as? ProbeOutcome.Playable)?.info
      info?.aspectRatio?.let { ratio -> updateState { it.copy(pictureAspect = ratio) } }
      val error = if (info != null) deck.insert(video, state.value.look) else null
      if (info == null || error != null) updateState { it.copy(failed = true) }
    }
  }

  private fun onTransport(transport: Transport) {
    val id = tapeId
    if (transport == Transport.Playing && id != null && !played) {
      played = true
      appScope.launch { repository.markPlayed(id) }
    }
    showOsd(transport)
  }

  /** The text shows on every change of mode and clears, except while the counter races. */
  private fun showOsd(transport: Transport) {
    osdTimer?.cancel()
    updateState { it.copy(osdVisible = transport != Transport.Empty) }
    if (transport == Transport.Empty || transport.winding) return
    osdTimer =
      viewModelScope.launch {
        delay(OsdHold)
        updateState { it.copy(osdVisible = false) }
      }
  }

  private fun changeLook(change: (VhsLook) -> VhsLook): Boolean {
    val look = change(state.value.look)
    if (look == state.value.look) return false
    updateState { it.copy(look = look) }
    deck.setLook(look)
    if (tapeId != null) {
      unsavedLook = look
      saveTimer?.cancel()
      saveTimer =
        viewModelScope.launch {
          delay(SaveDelay)
          flushLook()
        }
    }
    return true
  }

  private fun close() {
    if (closed) return
    closed = true
    session.close()
  }

  private class SearchHold(
    val beganSearch: Boolean,
  )

  @Immutable
  internal data class State(
    val transport: Transport = Transport.Empty,
    /** In whole seconds, so the screen is redrawn once a second and not on every tick. */
    val counter: Duration = Duration.ZERO,
    val look: VhsLook = VhsLook(),
    /** The name the user gave the tape, or null when it is known by its date. */
    val name: String? = null,
    val madeAt: Instant? = null,
    val sleeve: Sleeve = Sleeve.Magenta,
    /** The export that is running, for any tape. */
    val export: ExportState.Running? = null,
    val pictureControls: Boolean = false,
    /** The on-screen display shows the tracking control and not the transport. */
    val trackingShown: Boolean = false,
    val osdVisible: Boolean = false,
    val pending: DeckButton? = null,
    /** The signed picture search speed, or null outside picture search. */
    val searchRate: Float? = null,
    val settling: Boolean = false,
    val failed: Boolean = false,
    val rewindReminder: Boolean = false,
    /** The width of the video over its height. */
    val pictureAspect: Float = TelevisionAspect,
    val fullscreen: Boolean = false,
    val controlsVisible: Boolean = true,
  ) {
    /** The width of the picture as it is shown over its height: a cropped picture is the television's shape. */
    val shownAspect: Float
      get() = if (look.shape == PictureShape.FourByThree) TelevisionAspect else pictureAspect
  }

  internal sealed interface Event {
    data object Ejected : Event

    data class OpenLabelMaker(
      val tape: TapeId,
    ) : Event

    data class OpenExport(
      val tape: TapeId,
    ) : Event
  }

  companion object {
    val OsdHold = 4.seconds
    val ControlsHold = 3.seconds
    val TrackingHold = 2.seconds
    const val TrackingCentre = 0.05f
    val SaveDelay = 500.milliseconds
    val BackgroundGrace = 700.milliseconds
    const val TelevisionAspect = 4f / 3f
  }
}

private val TransportButton.search: Transport?
  get() =
    when (this) {
      TransportButton.FastForward -> Transport.Cue
      TransportButton.Rewind -> Transport.Review
      TransportButton.Play, TransportButton.Pause, TransportButton.Stop -> null
    }

private val VideoInfo.aspectRatio: Float?
  get() = displaySize.takeIf { it.width > 0 && it.height > 0 }?.let { it.width.toFloat() / it.height }

private val DeckState.restsAtTheEnd: Boolean
  get() = transport == Transport.Stopped && duration > Duration.ZERO && counter >= duration
