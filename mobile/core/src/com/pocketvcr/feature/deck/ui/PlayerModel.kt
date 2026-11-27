package com.pocketvcr.feature.deck.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.CountBucket
import com.pocketvcr.core.domain.analytics.counted
import com.pocketvcr.core.domain.crash.CrashReporter
import com.pocketvcr.core.domain.crash.FailureTrigger
import com.pocketvcr.core.domain.crash.reportFailure
import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.domain.deck.DeckPhase
import com.pocketvcr.core.domain.deck.DeckSessionFactory
import com.pocketvcr.core.domain.deck.InsertResult
import com.pocketvcr.core.domain.deck.InsertStep
import com.pocketvcr.core.domain.deck.InsertTape
import com.pocketvcr.core.domain.deck.MechanismStep
import com.pocketvcr.core.domain.deck.Settle
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.SeedSource
import com.pocketvcr.core.domain.look.TallTube
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.look.WideTube
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.selling
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.app.opensTapeOnLogo
import com.pocketvcr.core.platform.media.PartPictures
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource

/**
 * Plays one tape on the deck, the one given to [insert]. It owns the deck session, so the player outlives recomposition and
 * a configuration change, and it only ever drives the deck. The player is never told what to do from
 * here: it is handed to the screen for its picture, and it is read for its first frame and for the
 * exact place of the frame on screen, which the deck's counter is a tick behind.
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class PlayerModel(
  sessions: DeckSessionFactory,
  private val settings: SettingsRepository,
  private val repository: TapeRepository,
  private val appScope: CoroutineScope,
  private val seeds: SeedSource,
  private val exports: ExportSession,
  private val feedback: DeckFeedback,
  private val timeSource: TimeSource.WithComparableMarks,
  private val membership: MembershipRepository,
  private val prepare: PrepareParts,
  pictures: PartPictures,
  private val insertTape: InsertTape,
  private val crashReporter: CrashReporter,
  private val appInfo: AppInfo,
  private val analytics: Analytics,
) : UiStateViewModel<PlayerModel.State, PlayerModel.Event>(
    State(
      look = settings.settings.value.defaultLook(),
      osdAlways = settings.settings.value.osdAlwaysOn,
      dateStamp = settings.settings.value.dateStamp,
      zoom = settings.settings.value.zoom,
      standing = membership.standing.value,
      selling = membership.selling,
    ),
  ) {
  private val session = sessions.open(viewModelScope)
  private val deck = session.deck
  private val contents = PlayerContents(viewModelScope, pictures)
  private var lifecycle = PlayerLifecycle.Idle
  private var loading: Job? = null
  private val gate = TakeoverGate()
  private var tapeId: TapeId? = null

  private var entry: PlayerEntry = PlayerEntry.FromShelf
  private var markedPlayed = false
  private val tally = DeckTally(timeSource)
  private val lookTally = LookTally()
  private val looks = LookSaver(viewModelScope, appScope, repository)
  private val lists =
    PlayerListControls(
      contents = contents,
      deck = deck,
      state = state,
      update = ::updateState,
      tapeId = { tapeId },
      position = { picture.currentPosition() },
      showControls = ::showControls,
      ejectThen = ::ejectThen,
    )
  private val slides = PictureSlides(appScope, repository, deck, state) { tapeId }
  private val ident =
    PlayerIdent(viewModelScope, deck, state, ::updateState, timeSource, live = { !lifecycle.leaving })
  private val chrome =
    PlayerChrome(viewModelScope, appScope, deck, feedback, settings, state, ::updateState, held = { hold != null })
  private val look =
    PlayerLookControls(
      scope = viewModelScope,
      deck = deck,
      settings = settings,
      looks = looks,
      state = state,
      update = ::updateState,
      pictureControls = ::pictureControls,
      membership = membership,
      openPack = { leaveFor(Event.OpenPack(it)) },
    )
  private var markedStage: TakeoverStage? = null
  private var markedStep: MechanismStep? = null
  private var hold: SearchHold? = null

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
          indexTarget = deck.indexTarget,
          part = deck.part,
          settle = deck.settle,
          settleLength = deck.settleLength,
          settleStartedAt = if (deck.settle == state.settle) state.settleStartedAt else timeSource.markNow(),
          frameShown = state.frameShown || deck.transport.showsPicture,
        ).withTakeover(deck.phase)
    }
    settings.settings.mergeState { state, current ->
      state.copy(osdAlways = current.osdAlwaysOn, dateStamp = current.dateStamp)
    }
    viewModelScope.launch {
      state
        .map { it.screenCrop }
        .distinctUntilChanged()
        .collect(deck::setScreenCrop)
    }
    viewModelScope.launch { prepare.parts.collect(contents::follow) }
    contents.state.mergeState { state, list -> state.copy(list = list) }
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
        if (event == DeckEvent.TapeEnd) tally.onTapeEnd()
        if (event is DeckEvent.Failed) {
          analytics.track(AnalyticsEvent.PlaybackFailed(event.error.counted))
          crashReporter.reportFailure(event.error, FailureTrigger.Playback)
          fail()
        }
      }
    }
  }

  /** Covers the player from its first frame, before the tape is known. The screen calls it as it composes. */
  fun begin() {
    if (lifecycle >= PlayerLifecycle.Begun) return
    lifecycle = PlayerLifecycle.Begun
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
    if (lifecycle >= PlayerLifecycle.Inserted) return
    lifecycle = PlayerLifecycle.Inserted
    this.entry = entry
    viewModelScope.launch {
      val tape = repository.tape(id).first()
      if (tape == null) {
        leave()
        return@launch
      }
      tapeId = id
      looks.tape = id
      val look = tape.look ?: settings.settings.value.defaultLook(seed = seeds.next())
      if (tape.look == null) looks.save(id, look)
      updateState {
        it.copy(
          look = look,
          name = tape.name,
          madeAt = tape.shotAt,
          videos = tape.parts.size,
          sleeve = tape.sleeve,
          pictureAspect = tape.frame.aspect,
          sizes = tape.sizes(),
        )
      }
      slides.follow(tape.parts)
      load(tape)
      // The look is the Model's from here on, so a later emission only renames the tape.
      repository.tape(id).collect { current ->
        if (current != null) {
          updateState {
            it.copy(name = current.name, sleeve = current.sleeve, videos = current.parts.size, sizes = current.sizes())
          }
          slides.follow(current.parts)
          contents.follow(current)
        }
      }
    }
  }

  /** The television does not draw the logo, as when motion is reduced, so the tape plays now. */
  fun skipIdent() = ident.skip()

  /** The one play and pause key pauses a playing deck and plays from every other mode. */
  fun press(button: TransportButton) {
    // A key ends the logo, and does what it would with the tape stopped at its start.
    ident.end()
    showControls()
    feedback.onPress()
    when (button) {
      TransportButton.PlayPause -> if (deck.state.value.transport == Transport.Playing) deck.pause() else deck.play()
      TransportButton.FastForward -> deck.fastForward()
      TransportButton.Rewind -> deck.rewind()
    }
  }

  /** The remote's index keys. At the last or first video the deck takes the press and does nothing. */
  fun index(forward: Boolean) {
    showControls()
    feedback.onPress()
    if (forward) deck.indexForward() else deck.indexBack()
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

  fun tubeSwitched(on: Boolean) = feedback.onTube(on)

  /** A tap on the takeover hides the rest of the insert. The deck is not hurried. */
  fun skipTakeover() {
    gate.skip(state.value.takeover)
    updateState { it.withTakeover() }
  }

  /** Reads the tape's videos again, and plays a tape that is in the deck as it is: the deck is never loaded twice. */
  fun retry() {
    ident.end()
    gate.reset()
    updateState { it.copy(failed = false, failure = null).withTakeover() }
    if (deck.state.value.transport == Transport.Empty) load() else deck.play()
  }

  /** The picture controls are not offered in fullscreen, where there is no room beside the picture. */
  fun pictureControls(open: Boolean) {
    updateState {
      val shown = open && !it.fullscreen
      it.copy(pictureControls = shown, remote = it.remote && !shown)
    }
    if (state.value.pictureControls) lists.close()
    if (state.value.pictureControls) look.loadPrices()
    if (!state.value.pictureControls) countLook()
  }

  fun list(open: Boolean) = lists.open(open)

  fun choose(part: PartId) = lists.choose(part)

  fun trim(part: PartId) = lists.trim(part)

  /** The remote covers the deck, so it and the picture controls are never out together. */
  fun remote(open: Boolean) {
    val shown = open && !state.value.fullscreen
    updateState { it.copy(remote = shown, pictureControls = it.pictureControls && !shown) }
    if (shown) lists.close()
    if (shown) tally.remoteOpened() else countLook()
  }

  /** The controls were put away: which of them moved is counted now, once. */
  private fun countLook() {
    lookTally.finish()?.let(analytics::track)
  }

  fun setWear(wear: Float) {
    lookTally.wear = true
    look.setWear(wear)
  }

  fun setTapeSpeed(speed: TapeSpeed) {
    lookTally.speed = true
    look.setTapeSpeed(speed)
  }

  fun setTracking(tracking: Float) {
    lookTally.tracking = true
    look.setTracking(tracking)
  }

  fun setShape(shape: PictureShape) {
    lookTally.shape = true
    look.setShape(shape)
  }

  /** A finger slides the cropped picture by [by] of its length along the way it has video left over. */
  fun slidePicture(by: Float) = slides.slide(by)

  fun slideEnded() = slides.settle()

  fun setFormat(format: TapeFormat) {
    lookTally.format = true
    look.setFormat(format)
  }

  fun setTvGlass(on: Boolean) {
    lookTally.glass = true
    look.setTvGlass(on)
  }

  fun resetLook() {
    lookTally.reset = true
    look.reset()
  }

  fun toggleDisplay() = chrome.toggleDisplay()

  fun setDateStamp(on: Boolean) = chrome.setDateStamp(on)

  fun toggleZoom() = chrome.toggleZoom()

  /**
   * The television has come to rest standing [tall] or lying wide, which the screen decides from
   * the room it has. ZOOM fills the tube as it now stands.
   */
  fun stand(tall: Boolean) = updateState { it.copy(tube = if (tall) TallTube else WideTube) }

  fun flashOsd() = chrome.flashOsd()

  fun touch() = chrome.touch()

  /** Fullscreen has no television to show the logo on, so it ends it with the tape stopped at its start. */
  fun fullscreen(on: Boolean) {
    if (on) ident.end()
    if (on) tally.fullscreenUsed()
    chrome.fullscreen(on)
  }

  fun showControls() = chrome.showControls()

  /** Back leaves fullscreen first, cancels a download or a copy that is under way, and ejects from the television. */
  fun back() {
    when {
      state.value.list.listed -> list(false)
      state.value.fullscreen -> fullscreen(false)
      state.value.remote -> remote(false)
      state.value.wait != null -> cancelWait()
      else -> eject()
    }
  }

  /**
   * Stops the download or the copy and goes back to where the user came from.
   */
  fun cancelWait() {
    if (state.value.wait == null) return
    loading?.cancel()
    leave()
  }

  fun background() = chrome.background()

  /**
   * Leaving for another screen does not stop the lifecycle, so nothing else stands the deck by. It
   * stays paused on return, or stopped where a wind landed. The look is saved first, because the screen reads it from the tape.
   */
  fun rename(): Unit = leaveFor(Event.OpenLabelMaker(tapeId ?: return))

  fun export(): Unit = leaveFor(Event.OpenExport(tapeId ?: return))

  /** The progress tag leads to the tape that is exporting, which need not be this one. */
  fun exportProgress() {
    val running = state.value.export ?: return export()
    leaveFor(Event.OpenExport(running.tape))
  }

  private fun leaveFor(event: Event) {
    ident.end()
    deck.standBy()
    looks.flush()
    viewModelScope.launch {
      looks.settle()
      emit(event)
    }
  }

  fun foreground() = chrome.foreground()

  /** An eject asked for during the load waits for it and the deck does not play meanwhile. The player closes without quiet, so the eject clip plays out. */
  fun eject() = ejectThen(Event.Ejected)

  private fun ejectThen(after: Event) {
    if (lifecycle.leaving) return
    lifecycle = PlayerLifecycle.Leaving
    updateState { it.copy(remote = false) }
    lists.close()
    loading?.cancel()
    looks.flush()
    viewModelScope.launch {
      deck.eject()
      close(quiet = false)
      emit(after)
    }
  }

  override fun onCleared() {
    looks.flush()
    close()
  }

  private fun leave() {
    if (lifecycle.leaving) return
    lifecycle = PlayerLifecycle.Leaving
    close()
    emit(Event.Ejected)
  }

  /**
   * Hands the deck the videos of [from], or of the tape as the shelf has it now, that play. A copy the
   * system interrupted ends the load quietly, without a dialog: the videos that were added are kept,
   * and the player's own Cancel never reaches here, because it cancels the load itself.
   */
  private fun load(from: Tape? = null) {
    if (lifecycle.leaving) return
    feedback.resume()
    loading =
      viewModelScope.launch {
        val id = tapeId ?: return@launch
        val tape = from ?: repository.tape(id).first()
        if (tape == null) {
          leave()
          return@launch
        }
        val startAt = (entry as? PlayerEntry.AtPart)?.part
        // The logo is the head of the tape, so a tape put back at a later video opens without it.
        val head = appInfo.opensTapeOnLogo && startAt == null && settings.settings.value.autoPlay
        val result =
          insertTape(tape, deck, startAt, look = { state.value.look }, holdPlay = head) { onInsertStep(tape, it) }
        when (result) {
          InsertResult.Inserted -> {
            gate.handOff()
            updateState { it.withTakeover() }
            if (head) ident.begin()
          }
          is InsertResult.Failed -> {
            gate.handOff()
            analytics.track(AnalyticsEvent.PlaybackFailed(result.error.counted))
            crashReporter.reportFailure(result.error, FailureTrigger.Playback)
            fail(result.error)
          }
          InsertResult.Interrupted -> {
            leave()
          }
        }
      }
  }

  private fun onInsertStep(
    tape: Tape,
    step: InsertStep,
  ) {
    when (step) {
      is InsertStep.Waiting -> {
        updateState { it.copy(wait = step.wait?.toPlayerWait()) }
      }
      is InsertStep.Sourced -> {
        updateState { it.copy(playing = step.sourced.parts.map { played -> played.part.id }) }
        contents.loaded(tape, step.sourced)
      }
      is InsertStep.Framed -> {
        updateState { it.copy(pictureAspect = step.frame.aspect) }
      }
    }
  }

  private fun fail(error: MediaError? = null) = updateState { it.copy(failed = true, failure = error).withTakeover() }

  /** A new step restarts the overlay's progress, and its start is kept so a recreated screen can resume it (conventions 8). */
  private fun State.withTakeover(phase: DeckPhase? = deck.state.value.phase): State {
    val stage = gate.stage(phase, failed, takeover, lifecycle.leaving)
    val step = if (stage == null) null else phase?.step ?: markedStep
    if (stage == markedStage && step == markedStep) return copy(takeover = stage)
    markedStage = stage
    markedStep = step
    return copy(takeover = stage, takeoverStartedAt = timeSource.markNow())
  }

  private fun onTransport(transport: Transport) {
    val id = tapeId
    tally.onTransport(transport)
    if (transport == Transport.Playing && id != null && !markedPlayed) {
      markedPlayed = true
      val videos = CountBucket.of(state.value.videos)
      appScope.launch {
        // The first play ever, as far as the shelf knows: no tape on it has been played before.
        val first = repository.tapes.first().none { it.lastPlayedAt != null }
        analytics.track(AnalyticsEvent.TapePlayed(first = first, videos = videos))
        repository.markPlayed(id)
      }
    }
    chrome.showOsd(transport)
  }

  private fun close(quiet: Boolean = true) {
    if (lifecycle == PlayerLifecycle.Closed) return
    lifecycle = PlayerLifecycle.Closed
    // The sitting ends here, however the player was left: an eject, Back or the screen going.
    countLook()
    tally.finish()?.let(analytics::track)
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
    /** The videos on the tape, as it holds them, before the player knows which of them play. */
    val videos: Int = 0,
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
    /** The date a tape was made is written on a camera's picture. */
    val dateStamp: Boolean = true,
    /**
     * The ZOOM key is on. It is read from the settings once and is the Model's from then on, as
     * the look is, so two quick presses never meet a stored value on its way back.
     */
    val zoom: Boolean = false,
    /** The on-screen display says what the ZOOM key did, and not the transport. */
    val zoomShown: Boolean = false,
    /** The ratio of the television's tube as it stands, which ZOOM fills. */
    val tube: PictureRatio = WideTube,
    /** The deck has shown a picture, so a stopped tape can show its frame and not a black one. */
    val frameShown: Boolean = false,
    val pending: DeckButton? = null,
    /** The signed picture search speed, or null outside picture search. */
    val searchRate: Float? = null,
    /** The video an index wind winds to, counting from 0. */
    val indexTarget: Int? = null,
    /** The video under the counter, counting from 0 among those that play. */
    val part: Int = 0,
    /** The videos the deck was handed, in order, which are the ones that play. */
    val playing: List<PartId> = emptyList(),
    /** The size of each video's picture, where it is known, which says how a crop cuts it. */
    val sizes: Map<PartId, IntSize> = emptyMap(),
    /** The list of what is on the tape: its rows and whether it is open. */
    val list: PlayerContents.State = PlayerContents.State(),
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
    /** Where the television is in the rewind logo at the head of the tape. */
    val ident: TapeIdent = TapeIdent.None,
    /** When the logo's clock started, once the takeover had gone, which the television draws it from. */
    val identStartedAt: ComparableTimeMark? = null,
    val standing: Standing = Standing(),
    val selling: Set<Pack> = emptySet(),
    val prices: StorePrices? = null,
  )

  internal sealed interface Event {
    data object Ejected : Event

    /** The tape is out of the deck, and the trim screen opens at [at] of the video [part]. */
    data class OpenTrim(
      val tape: TapeId,
      val part: PartId,
      /** Where the picture opens in the video, or null when the tape was not at the video. */
      val at: Duration?,
    ) : Event

    data class OpenLabelMaker(
      val tape: TapeId,
    ) : Event

    data class OpenExport(
      val tape: TapeId,
    ) : Event

    data class OpenPack(
      val pack: Pack,
    ) : Event
  }

  companion object {
    const val TelevisionAspect = 4f / 3f
  }
}
