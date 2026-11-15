package com.pocketvcr.feature.deck.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.domain.deck.DeckPhase
import com.pocketvcr.core.domain.deck.DeckSessionFactory
import com.pocketvcr.core.domain.deck.MechanismStep
import com.pocketvcr.core.domain.deck.Settle
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.SeedSource
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSound
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.membership.allows
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackChoice
import com.pocketvcr.core.domain.store.packChoices
import com.pocketvcr.core.domain.store.selling
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.DownloadProgress
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.TapeCopies
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.ui.components.TransportButton
import com.pocketvcr.ui.components.takeover.TakeoverStage
import com.pocketvcr.ui.navigation.PlayerEntry
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource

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
  private val feedback: DeckFeedback,
  private val copies: TapeCopies,
  private val downloads: VideoDownloads,
  private val timeSource: TimeSource.WithComparableMarks,
  private val membership: MembershipRepository,
) : UiStateViewModel<PlayerModel.State, PlayerModel.Event>(
    State(
      look = settings.settings.value.defaultLook(),
      osdAlways = settings.settings.value.osdAlwaysOn,
      standing = membership.standing.value,
      selling = membership.selling,
    ),
  ) {
  private val session = sessions.open(viewModelScope)
  private var pricing: Job? = null
  private val deck = session.deck
  private var video: VideoRef? = null
  private var began = false
  private var inserted = false
  private val gate = TakeoverGate()
  private var tapeId: TapeId? = null
  private var tape: Tape? = null
  private var entry = PlayerEntry.FromShelf
  private var deckTookTape = false
  private var markedPlayed = false
  private val looks = LookSaver(viewModelScope, appScope, repository)
  private var loadJob: Job? = null
  private var markedStage: TakeoverStage? = null
  private var markedStep: MechanismStep? = null
  private var osdTimer: Job? = null
  private var controlsTimer: Job? = null
  private var trackingTimer: Job? = null
  private var speedTimer: Job? = null
  private var backgroundTimer: Job? = null
  private var hold: SearchHold? = null
  private var leaving = false
  private var closed = false

  val picture: TapePlayer
    get() = session.picture

  /** How much of the tape has been played, from 0 to 1. It is kept out of [State], which would redraw the screen with each tick. */
  val played: StateFlow<Float> =
    deck.state
      .map { it.played }
      .distinctUntilChanged()
      .stateIn(viewModelScope, SharingStarted.Eagerly, 0f)

  init {
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
  }

  init {
    exports.state.mergeState { state, export ->
      state.copy(export = export as? ExportState.Running)
    }
    deck.state.mergeState { state, deck ->
      state
        .copy(
          transport = deck.transport,
          counter = deck.counter.inWholeSeconds.seconds,
          duration = deck.duration,
          phase = deck.phase,
          pending = deck.pending,
          searchRate = deck.searchRate,
          settle = deck.settle,
          settleLength = deck.settleLength,
          settleStartedAt = if (deck.settle == state.settle) state.settleStartedAt else timeSource.markNow(),
          frameShown = state.frameShown || deck.transport.showsPicture,
        ).withTakeover(deck.phase)
    }
    settings.settings.mergeState { state, current -> state.copy(osdAlways = current.osdAlwaysOn) }
    viewModelScope.launch {
      picture.events.collect { event ->
        if (event is TapePlayerEvent.FirstFrameShown) updateState { it.copy(frameShown = true) }
      }
    }
    viewModelScope.launch {
      deck.state
        .map { it.transport }
        .distinctUntilChanged()
        .collect(::onTransport)
    }
    viewModelScope.launch {
      deck.events.collect { event ->
        feedback.onEvent(event)
        if (event is DeckEvent.Failed) fail()
      }
    }
  }

  /** Covers the player from its first frame, before the tape is known. The screen calls it as it composes. */
  fun begin() {
    if (began) return
    began = true
    gate.begin()
    updateState { it.withTakeover() }
  }

  /**
   * Puts the tape [id] in the deck. The screen asks again each time it returns, and only the first
   * counts. A tape that is no longer on the shelf sends the player back to it.
   */
  fun insert(
    id: TapeId,
    entry: PlayerEntry = PlayerEntry.FromShelf,
  ) {
    begin()
    if (inserted) return
    inserted = true
    this.entry = entry
    viewModelScope.launch {
      val tape = repository.tape(id).first()
      if (tape == null) {
        leave()
        return@launch
      }
      tapeId = id
      this@PlayerModel.tape = tape
      looks.tape = id
      val look = tape.look ?: settings.settings.value.defaultLook(seed = seeds.next())
      if (tape.look == null) looks.save(id, look)
      updateState { it.copy(look = look, name = tape.name, madeAt = tape.shotAt, sleeve = tape.sleeve) }
      video = tape.video
      load(tape.video)
      // The look is the Model's from here on, so a later emission only renames the tape.
      repository.tape(id).collect { current ->
        if (current != null) updateState { it.copy(name = current.name, sleeve = current.sleeve) }
      }
    }
  }

  /** The one play and pause key pauses a playing deck and plays from every other mode. */
  fun press(button: TransportButton) {
    showControls()
    feedback.onPress()
    when (button) {
      TransportButton.PlayPause -> if (deck.state.value.transport == Transport.Playing) deck.pause() else deck.play()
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
      if (!searching) press(button) else feedback.onPress()
      deck.holdSearch(true)
      return
    }
    val ended = hold ?: return
    hold = null
    if (ended.beganSearch) deck.releaseSearch() else deck.holdSearch(false)
  }

  /** A tap on the takeover hides the rest of the insert. The deck is not hurried. */
  fun skipTakeover() {
    gate.skip(state.value.takeover)
    updateState { it.withTakeover() }
  }

  fun retry() {
    gate.reset()
    updateState { it.copy(failed = false, failure = null).withTakeover() }
    val video = video ?: return
    if (deck.state.value.transport == Transport.Empty) load(video) else deck.play()
  }

  /** The picture controls are not offered in fullscreen, where there is no room beside the picture. */
  fun pictureControls(open: Boolean) {
    updateState {
      val shown = open && !it.fullscreen
      it.copy(pictureControls = shown, remote = it.remote && !shown)
    }
    if (state.value.pictureControls) loadPrices()
  }

  /** The prices on the formats that are sold, asked for once, when the controls first open. */
  private fun loadPrices() {
    if (pricing != null || !membership.storeOpen) return
    pricing =
      viewModelScope.launch {
        val prices = membership.prices()
        updateState { it.copy(prices = prices) }
      }
  }

  /** The remote covers the deck, so it and the picture controls are never out together. */
  fun remote(open: Boolean) {
    updateState {
      val shown = open && !it.fullscreen
      it.copy(remote = shown, pictureControls = it.pictureControls && !shown)
    }
  }

  fun setWear(wear: Float) {
    changeLook { it.copy(wear = wear.coerceIn(0f, 1f)) }
  }

  /** The new speed shows alone in the corner of the picture for a moment, without the rest of the display. */
  fun setTapeSpeed(speed: TapeSpeed) {
    if (changeLook { it.copy(tapeSpeed = speed) }) flashSpeed()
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

  /** The gate's sheet takes the place of the picture controls, since the two are never up together. */
  fun setShape(shape: PictureShape) {
    if (shape in state.value.lockedShapes) {
      pictureControls(false)
      emit(Event.OpenGate(Gate.Shape))
      return
    }
    changeLook { it.copy(shape = shape) }
  }

  /** A format that is not owned is not put on the tape: its pack's page is where it is seen. */
  fun setFormat(format: TapeFormat) {
    val choice = state.value.formats.firstOrNull { it.value == format } ?: return
    if (choice.usable) {
      changeLook { it.copy(format = format) }
    } else {
      pictureControls(false)
      leaveFor(Event.OpenPack(format.pack))
    }
  }

  fun setSound(sound: TapeSound) {
    changeLook { it.copy(sound = sound) }
  }

  fun setTvGlass(on: Boolean) {
    changeLook { it.copy(tvGlass = on) }
  }

  /**
   * Back to the look settings give a new tape. The seed stays, so the tape keeps its own noise,
   * and so does the format, which is the kind of tape and not a setting of it.
   */
  fun resetLook() {
    val speed = state.value.look.tapeSpeed
    changeLook {
      settings.settings.value
        .defaultLook(seed = it.seed)
        .copy(format = it.format)
    }
    if (state.value.look.tapeSpeed != speed) flashSpeed()
  }

  /** The DISPLAY key: the on-screen display stays up, or hides again after a few seconds. */
  fun toggleDisplay() {
    val on = !state.value.osdAlways
    appScope.launch { settings.update { it.copy(osdAlwaysOn = on) } }
    flashOsd()
  }

  /** A tap on the television brings the on-screen display up for its usual time. */
  fun flashOsd() {
    showOsd(deck.state.value.transport)
  }

  /** A tap on the picture in fullscreen brings the controls and the display back. */
  fun touch() {
    showControls()
    flashOsd()
  }

  fun fullscreen(on: Boolean) {
    updateState { it.copy(fullscreen = on, pictureControls = it.pictureControls && !on, remote = it.remote && !on) }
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

  /** Back leaves fullscreen first, cancels a download or a copy that is under way, and ejects from the television. */
  fun back() {
    when {
      state.value.fullscreen -> fullscreen(false)
      state.value.remote -> remote(false)
      state.value.wait != null -> cancelWait()
      else -> eject()
    }
  }

  /**
   * Stops the download or the copy and goes back to where the user came from. A new tape is taken
   * off the shelf, as if it was never added.
   */
  fun cancelWait() {
    if (state.value.wait == null) return
    loadJob?.cancel()
    if (entry == PlayerEntry.NewTape) dropTape()
    leave()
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
        deck.pauseThenQuiet(feedback)
      }
  }

  /**
   * Leaving for another screen does not stop the lifecycle, so nothing else pauses the deck. It
   * stays paused on return. The look is saved first, because the screen reads it from the tape.
   */
  fun rename(): Unit = leaveFor(Event.OpenLabelMaker(tapeId ?: return))

  fun export(): Unit = leaveFor(Event.OpenExport(tapeId ?: return))

  /** The progress tag leads to the tape that is exporting, which need not be this one. */
  fun exportProgress() {
    val running = state.value.export ?: return export()
    leaveFor(Event.OpenExport(running.tape))
  }

  private fun leaveFor(event: Event) {
    val transport = deck.state.value.transport
    if (transport == Transport.Playing || transport.searching) deck.pause()
    looks.flush()
    viewModelScope.launch {
      looks.settle()
      emit(event)
    }
  }

  fun foreground() {
    backgroundTimer?.cancel()
    feedback.resume()
  }

  /** An eject asked for during the load waits for it and the deck does not play meanwhile. The player closes without quiet, so the eject clip plays out. */
  fun eject() {
    if (leaving) return
    leaving = true
    updateState { it.copy(remote = false) }
    loadJob?.cancel()
    looks.flush()
    if (entry == PlayerEntry.NewTape && state.value.failed && !deckTookTape) dropTape()
    viewModelScope.launch {
      deck.eject()
      close(quiet = false)
      emit(Event.Ejected)
    }
  }

  override fun onCleared() {
    looks.flush()
    close()
  }

  private fun leave() {
    if (leaving) return
    leaving = true
    close()
    emit(Event.Ejected)
  }

  private fun load(video: VideoRef) {
    if (leaving) return
    feedback.resume()
    loadJob =
      viewModelScope.launch {
        val info = if (downloaded(video)) (prober.probe(video) as? ProbeOutcome.Playable)?.info else null
        info?.aspectRatio?.let { ratio -> updateState { it.copy(pictureAspect = ratio) } }
        val played = if (info != null) played(video, info) else Played.Failed(MediaError.Unreadable)
        if (leaving) return@launch
        val error = if (played is Played.Ready) deck.insert(played.video, state.value.look) else null
        deckTookTape = played is Played.Ready && error == null
        gate.handOff()
        if (deckTookTape) updateState { it.withTakeover() } else fail((played as? Played.Failed)?.error)
      }
  }

  /** Brings [video] onto the device when it is not there, which the takeover waits for. False when it cannot be. */
  private suspend fun downloaded(video: VideoRef): Boolean {
    if (downloads.pending(video) == null) return true
    return waiting(PlayerWait.Reason.Downloading) { progress ->
      downloads.download(video).onEach { if (it is DownloadProgress.Running) progress(it.fraction) }.lastOrNull()
    } == DownloadProgress.Finished
  }

  private suspend fun <T> waiting(
    reason: PlayerWait.Reason,
    work: suspend (progress: (Float) -> Unit) -> T,
  ): T {
    updateState { it.copy(wait = PlayerWait(reason, fraction = 0f)) }
    try {
      return work { fraction -> updateState { it.copy(wait = PlayerWait(reason, fraction)) } }
    } finally {
      updateState { it.copy(wait = null) }
    }
  }

  /**
   * What the deck plays for [video]: the video itself, or its copy when it is larger than 1080p
   *. The copy is made first when the tape has none that plays, which the takeover waits for.
   */
  private suspend fun played(
    video: VideoRef,
    info: VideoInfo,
  ): Played {
    val id = tapeId
    if (!info.needsCopy || id == null) return Played.Ready(video)
    copies.find(id)?.let { stored ->
      if (prober.probe(stored) is ProbeOutcome.Playable) return Played.Ready(stored)
      copies.delete(id)
    }
    val last =
      waiting(PlayerWait.Reason.Copying) { progress ->
        copies.make(id, video, info).onEach { if (it is ExportProgress.Running) progress(it.fraction) }.lastOrNull()
      }
    return when (last) {
      is ExportProgress.Finished -> Played.Ready(last.output)
      is ExportProgress.Failed -> Played.Failed(last.error)
      else -> Played.Failed(MediaError.Unknown(UnfinishedCopy))
    }
  }

  /** The tape is put back as it was before it was added: off the shelf, with nothing kept for it. */
  private fun dropTape() {
    val tape = tape ?: return
    appScope.launch {
      repository.remove(tape.id)
      repository.discard(tape)
    }
  }

  private fun fail(error: MediaError? = null) = updateState { it.copy(failed = true, failure = error).withTakeover() }

  /** A new step restarts the overlay's progress, and its start is kept so a recreated screen can resume it (conventions 8). */
  private fun State.withTakeover(phase: DeckPhase? = deck.state.value.phase): State {
    val stage = gate.stage(phase, failed, takeover, leaving)
    val step = if (stage == null) null else phase?.step ?: markedStep
    if (stage == markedStage && step == markedStep) return copy(takeover = stage)
    markedStage = stage
    markedStep = step
    return copy(takeover = stage, takeoverStartedAt = timeSource.markNow())
  }

  private fun onTransport(transport: Transport) {
    val id = tapeId
    if (transport == Transport.Playing && id != null && !markedPlayed) {
      markedPlayed = true
      appScope.launch { repository.markPlayed(id) }
    }
    showOsd(transport)
  }

  private fun flashSpeed() {
    speedTimer?.cancel()
    updateState { it.copy(speedShown = true) }
    speedTimer =
      viewModelScope.launch {
        delay(SpeedHold)
        updateState { it.copy(speedShown = false) }
      }
  }

  /** The text shows on every change of mode and clears, except while the counter races or a search runs. */
  private fun showOsd(transport: Transport) {
    osdTimer?.cancel()
    updateState { it.copy(osdVisible = transport != Transport.Empty) }
    if (transport == Transport.Empty || transport.winding || transport.searching) return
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
    looks.change(look)
    return true
  }

  private fun close(quiet: Boolean = true) {
    if (closed) return
    closed = true
    if (quiet) feedback.quiet()
    session.close()
  }

  @Immutable
  internal data class State(
    val transport: Transport = Transport.Empty,
    /** In whole seconds, so the screen is redrawn once a second and not on every tick. */
    val counter: Duration = Duration.ZERO,
    val duration: Duration = Duration.ZERO,
    /** The step the deck is in while a cassette goes in or comes out. */
    val phase: DeckPhase? = null,
    val look: VhsLook = VhsLook(),
    /** The name the user gave the tape, or null when it is known by its date. */
    val name: String? = null,
    val madeAt: Instant? = null,
    val sleeve: Sleeve = Sleeve.Magenta,
    /** The export that is running, for any tape. */
    val export: ExportState.Running? = null,
    val pictureControls: Boolean = false,
    /** The remote is out, over the deck. */
    val remote: Boolean = false,
    /** The on-screen display shows the tracking control and not the transport. */
    val trackingShown: Boolean = false,
    /** The tape speed shows alone in the corner, after it was changed. */
    val speedShown: Boolean = false,
    val osdVisible: Boolean = false,
    /** The DISPLAY key is on, so the on-screen display does not hide. */
    val osdAlways: Boolean = false,
    /** The deck has shown a picture, so a stopped tape can show its frame and not a black one. */
    val frameShown: Boolean = false,
    val pending: DeckButton? = null,
    /** The signed picture search speed, or null outside picture search. */
    val searchRate: Float? = null,
    /** Why the servo is re-locking, so the picture is scrambled. */
    val settle: Settle? = null,
    /** How long [settle] lasts. */
    val settleLength: Duration = Duration.ZERO,
    /** When [settle] began, which the picture's lock-in and bounce count from (conventions 8). */
    val settleStartedAt: ComparableTimeMark? = null,
    val failed: Boolean = false,
    /** Why the tape could not be loaded, when that is known. */
    val failure: MediaError? = null,
    /** What the takeover is waiting for before the deck can take the tape, or null when it waits for nothing. */
    val wait: PlayerWait? = null,
    /** The width of the video over its height. */
    val pictureAspect: Float = TelevisionAspect,
    val fullscreen: Boolean = false,
    val controlsVisible: Boolean = true,
    /** The step of the tape insert or eject takeover that covers the player, or null when there is none. */
    val takeover: TakeoverStage? = null,
    /** When the takeover's current step began, which the overlay's progress counts from. */
    val takeoverStartedAt: ComparableTimeMark? = null,
    val standing: Standing = Standing(),
    val selling: Set<Pack> = emptySet(),
    val prices: StorePrices? = null,
  ) {
    /** The formats to pick from. One that is not usable opens its pack's page. */
    val formats: List<PackChoice<TapeFormat>>
      get() = packChoices(TapeFormat.entries, TapeFormat::pack, look.format, standing, selling, prices)

    /**
     * The shapes that are the card's. The shape the tape already has is never one of them, so a
     * tape that was cropped before a refund keeps its shape.
     */
    val lockedShapes: Set<PictureShape>
      get() = PictureShape.entries.filterTo(mutableSetOf()) { !standing.allows(it) && it != look.shape }

    /** The width of the picture as it is shown over its height: a cropped picture is the shape it was cropped to. */
    val shownAspect: Float
      get() = look.shape.crop?.aspect ?: pictureAspect

    val osdShown: Boolean
      get() = osdVisible || (osdAlways && transport != Transport.Empty)
  }

  private sealed interface Played {
    data class Ready(
      val video: VideoRef,
    ) : Played

    data class Failed(
      val error: MediaError,
    ) : Played
  }

  internal sealed interface Event {
    data object Ejected : Event

    data class OpenLabelMaker(
      val tape: TapeId,
    ) : Event

    data class OpenExport(
      val tape: TapeId,
    ) : Event

    data class OpenGate(
      val gate: Gate,
    ) : Event

    data class OpenPack(
      val pack: Pack,
    ) : Event
  }

  companion object {
    val OsdHold = 4.seconds
    val ControlsHold = 3.seconds
    val TrackingHold = 2.seconds
    val SpeedHold = 2.seconds
    const val TrackingCentre = 0.05f
    val SaveDelay = 500.milliseconds
    val BackgroundGrace = 700.milliseconds
    const val TelevisionAspect = 4f / 3f
    private const val UnfinishedCopy = "the copy ended without finishing"
  }
}
