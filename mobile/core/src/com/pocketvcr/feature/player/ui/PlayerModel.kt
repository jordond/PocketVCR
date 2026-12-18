package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.crash.reportFailure
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.domain.deck.DeckSessionFactory
import com.pocketvcr.core.domain.deck.InsertTape
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.look.SeedGenerator
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.store.selling
import com.pocketvcr.core.domain.tape.play.MarkPlayed
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.deck.DeckPhase
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TallTube
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.look.WideTube
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.crash.CrashReporter
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.pictures.PartPictures
import com.pocketvcr.navigation.PlayerEntry
import com.pocketvcr.ui.hardware.deck.TransportButton
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.TimeSource

private val Log = Logger.withTag("PlayerModel")

/**
 * Owns the deck session, so the player outlives recomposition and a configuration change. The Model only ever drives
 * the deck, and the player is never told what to do from here: [picture] is an object to draw, not a value to show or
 * a player to command. The player is read for its
 * first frame and for the exact place of the frame on screen, which the deck's counter is a tick behind. [played], from
 * 0 to 1, moves with every tick and is read only while drawing: folded into [State], it would redraw the screen every
 * tick.
 */
@AssistedInject
internal class PlayerModel(
  @Assisted tape: TapeId,
  @Assisted entry: PlayerEntry,
  sessions: DeckSessionFactory,
  private val settings: SettingsRepository,
  private val repository: TapeRepository,
  private val appScope: CoroutineScope,
  seeds: SeedGenerator,
  private val exports: ExportSession,
  private val feedback: DeckFeedback,
  private val timeSource: TimeSource.WithComparableMarks,
  private val membership: MembershipRepository,
  private val prepare: PrepareParts,
  pictures: PartPictures,
  insertTape: InsertTape,
  private val crashReporter: CrashReporter,
  appInfo: AppInfo,
  private val analytics: PlayerAnalytics,
  private val markPlayed: MarkPlayed,
  gates: GateRequests,
) : UiStateViewModel<PlayerModel.State, PlayerModel.Event>(
    State(
      look = settings.settings.value.defaultLook(),
      osd =
        PlayerOsdState(
          always = settings.settings.value.osdAlwaysOn,
          dateStamp = settings.settings.value.dateStamp,
        ),
      chrome = PlayerChromeState(zoom = settings.settings.value.zoom),
      store =
        PlayerStoreState(
          standing = membership.standing.value,
          selling = membership.selling,
          storeOpen = membership.storeOpen,
          deck = settings.settings.value.deckStyle,
        ),
    ),
  ) {
  private val session = sessions.open(viewModelScope)
  private val deck = session.deck
  private val contents = PlayerContents(viewModelScope, pictures)
  private var lifecycle = PlayerLifecycle.Live
  private val gate = TakeoverGate(timeSource)
  private val tapeId: TapeId?
    get() = insertion.tapeId
  private var markedPlayed = false
  private val looks = LookSaver(viewModelScope, appScope, repository)
  private val lists =
    PlayerListControls(
      contents = contents,
      deck = deck,
      state = state,
      updateChrome = ::updateChrome,
      updateList = ::updateList,
      tapeId = { tapeId },
      position = { picture.currentPosition() },
      showControls = ::showControls,
      ejectThen = ::ejectThen,
    )
  private val slides = PictureSlides(appScope, repository, deck, state) { tapeId }
  private val ident =
    PlayerIdent(viewModelScope, deck, state, ::updateLoad, timeSource, live = { !lifecycle.leaving })
  private val chrome =
    PlayerChrome(
      scope = viewModelScope,
      appScope = appScope,
      deck = deck,
      feedback = feedback,
      settings = settings,
      state = state,
      updateChrome = ::updateChrome,
      updateOsd = ::updateOsd,
      held = { keys.held },
    )
  private val look =
    PlayerLookControls(
      scope = viewModelScope,
      deck = deck,
      settings = settings,
      looks = looks,
      state = state,
      updateLook = ::updateLook,
      updateOsd = ::updateOsd,
      updateStore = ::updateStore,
      pictureControls = ::pictureControls,
      membership = membership,
      analytics = analytics,
      openPack = { leaveFor(Event.OpenPack(it)) },
      gates = gates,
    )
  private val insertion =
    PlayerInsert(
      scope = viewModelScope,
      entry = entry,
      deck = deck,
      repository = repository,
      settings = settings,
      seeds = seeds,
      insertTape = insertTape,
      appInfo = appInfo,
      crashReporter = crashReporter,
      analytics = analytics,
      feedback = feedback,
      gate = gate,
      ident = ident,
      looks = looks,
      slides = slides,
      contents = contents,
      state = state,
      updateState = ::updateState,
      cover = { updateState { it.withTakeover() } },
      fail = ::fail,
      leaving = { lifecycle.leaving },
      leave = ::leave,
    )
  private val keys = PlayerKeys(deck, feedback, ident, showControls = ::showControls)

  val picture: TapePlayer
    get() = session.picture

  val played: StateFlow<Float> =
    deck.state
      .map { it.played }
      .distinctUntilChanged()
      .stateIn(viewModelScope, SharingStarted.Eagerly, 0f)

  init {
    membership.standing.mergeState { state, standing -> state.copy(store = state.store.copy(standing = standing)) }
    exports.state.mergeState { state, export ->
      state.copy(export = export as? ExportState.Running)
    }
    deck.state.mergeState { state, deck ->
      state.copy(deck = deck.shownAfter(state.deck, timeSource::markNow)).withTakeover(deck.phase)
    }
    settings.settings.mergeState { state, current ->
      state.copy(
        osd = state.osd.copy(always = current.osdAlwaysOn, dateStamp = current.dateStamp),
        store = state.store.copy(deck = current.deckStyle),
      )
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
        if (event is TapePlayerEvent.FirstFrameShown) updateState { it.copy(deck = it.deck.copy(frameShown = true)) }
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
        if (event == DeckEvent.TapeEnd) analytics.onTapeEnd()
        if (event is DeckEvent.Failed) {
          analytics.playbackFailed(event.error)
          crashReporter.reportFailure(event.error, FailureTrigger.Playback)
          fail()
        }
      }
    }
    // The takeover covers the player from its first frame, before the tape is known.
    gate.begin()
    updateState { it.withTakeover() }
    insertion.insert(tape)
  }

  private fun updateLook(change: (VhsLook) -> VhsLook) = updateState { it.copy(look = change(it.look)) }

  private fun updateOsd(change: (PlayerOsdState) -> PlayerOsdState) = updateState { it.copy(osd = change(it.osd)) }

  private fun updateChrome(change: (PlayerChromeState) -> PlayerChromeState) =
    updateState { it.copy(chrome = change(it.chrome)) }

  private fun updateLoad(change: (PlayerLoadState) -> PlayerLoadState) = updateState { it.copy(load = change(it.load)) }

  private fun updateStore(change: (PlayerStoreState) -> PlayerStoreState) =
    updateState { it.copy(store = change(it.store)) }

  private fun updateList(change: (PlayerContents.State) -> PlayerContents.State) =
    updateState { it.copy(list = change(it.list)) }

  fun skipIdent() = ident.skip()

  fun press(button: TransportButton) = keys.press(button)

  fun index(forward: Boolean) = keys.index(forward)

  fun hold(
    button: TransportButton,
    held: Boolean,
  ) = keys.hold(button, held)

  fun tubeSwitched(on: Boolean) = feedback.onTube(on)

  fun skipTakeover() {
    gate.skip(state.value.load.takeover)
    updateState { it.withTakeover() }
  }

  /**
   * Reads the tape's videos again, and plays a tape that is in the deck as it is: the deck is never loaded twice.
   */
  fun retry() {
    ident.end()
    gate.reset()
    updateState { it.copy(load = it.load.copy(failed = false, failure = null)).withTakeover() }
    if (deck.state.value.transport == Transport.Empty) insertion.load() else deck.play()
  }

  /**
   * The picture controls are not offered in fullscreen, where there is no room beside the picture.
   */
  fun pictureControls(open: Boolean) {
    updateState {
      val shown = open && !it.chrome.fullscreen
      it.copy(chrome = it.chrome.copy(pictureControls = shown, remote = it.chrome.remote && !shown))
    }
    if (state.value.chrome.pictureControls) lists.close()
    if (state.value.chrome.pictureControls) look.loadPrices()
    if (!state.value.chrome.pictureControls) analytics.controlsPutAway()
  }

  fun list(open: Boolean) = lists.open(open)

  fun choose(part: PartId) = lists.choose(part)

  fun trim(part: PartId) = lists.trim(part)

  /**
   * The remote covers the deck, so it and the picture controls are never out together.
   */
  fun remote(open: Boolean) {
    val shown = open && !state.value.chrome.fullscreen
    updateState {
      it.copy(
        chrome = it.chrome.copy(remote = shown, pictureControls = it.chrome.pictureControls && !shown),
      )
    }
    if (shown) lists.close()
    if (shown) analytics.remoteOpened() else analytics.controlsPutAway()
  }

  fun setWear(wear: Float) = look.setWear(wear)

  fun setTapeSpeed(speed: TapeSpeed) = look.setTapeSpeed(speed)

  fun setTracking(tracking: Float) = look.setTracking(tracking)

  fun setShape(shape: PictureShape) = look.setShape(shape)

  fun slidePicture(by: Float) = slides.slide(by)

  fun slideEnded() = slides.settle()

  fun setFormat(format: TapeFormat) = look.setFormat(format)

  fun setDeck(deck: DeckStyle) = look.setDeck(deck)

  fun setTvGlass(on: Boolean) = look.setTvGlass(on)

  fun setTapeHiss(on: Boolean) = look.setTapeHiss(on)

  fun resetLook() = look.reset()

  fun toggleDisplay() = chrome.toggleDisplay()

  fun setDateStamp(on: Boolean) = chrome.setDateStamp(on)

  fun toggleZoom() = chrome.toggleZoom()

  fun stand(tall: Boolean) = updateState { it.copy(chrome = it.chrome.copy(tube = if (tall) TallTube else WideTube)) }

  fun flashOsd() = chrome.flashOsd()

  fun touch() = chrome.touch()

  /**
   * Fullscreen has no television to show the logo on, so it ends the logo with the tape stopped at its start.
   */
  fun fullscreen(on: Boolean) {
    if (on) ident.end()
    if (on) analytics.fullscreenUsed()
    chrome.fullscreen(on)
  }

  fun showControls() = chrome.showControls()

  /**
   * Leaves at once while the tape is still going in, without playing the eject: the insert stops where it is.
   */
  fun back() {
    when {
      state.value.list.listed -> list(false)
      state.value.chrome.pictureControls -> pictureControls(false)
      state.value.chrome.fullscreen -> fullscreen(false)
      state.value.chrome.remote -> remote(false)
      state.value.load.wait != null -> abandon()
      state.value.load.takeover
        ?.reversed == false -> abandon()
      else -> eject()
    }
  }

  fun cancelWait() {
    if (state.value.load.wait == null) return
    abandon()
  }

  private fun abandon() {
    insertion.cancel()
    leave()
  }

  fun background() = chrome.background()

  /**
   * Leaving for another screen does not stop the lifecycle, so nothing else stands the deck by. It
   * stays paused on return, or stopped where a wind landed. The look is saved first, because the screen reads it from the tape.
   */
  fun rename(): Unit = leaveFor(Event.OpenLabelMaker(tapeId ?: return))

  fun export(): Unit = leaveForExport(tapeId ?: return)

  fun exportProgress() {
    val running = state.value.export ?: return export()
    leaveForExport(running.tape)
  }

  /**
   * The copy and its preview read the videos too, so the deck lets go of them until the player is shown again. The
   * deck stands by first, so the tape is paused where it was let go of.
   */
  private fun leaveForExport(tape: TapeId) {
    leaveFor(Event.OpenExport(tape))
    session.putAway()
  }

  /**
   * The screen is in sight again: reads the videos again if they were let go of, paused where the tape was.
   */
  fun shown() {
    if (lifecycle.leaving) return
    viewModelScope.launchReporting(Log, "Could not read the tape again") {
      session.takeOut()?.let { error ->
        crashReporter.reportFailure(error, FailureTrigger.Playback)
        fail(error)
      }
    }
  }

  private fun leaveFor(event: Event) {
    ident.end()
    deck.standBy()
    looks.flush()
    viewModelScope.launchReporting(Log, "Could not keep the look before leaving", onFailure = { emit(event) }) {
      looks.settle()
      emit(event)
    }
  }

  fun foreground() = chrome.foreground()

  /**
   * An eject asked for during the load waits for it, and the deck does not play meanwhile. The player closes without
   * quiet, so the eject clip plays out.
   */
  fun eject() = ejectThen(Event.Ejected)

  private fun ejectThen(after: Event) {
    if (lifecycle.leaving) return
    lifecycle = PlayerLifecycle.Leaving
    updateState { it.copy(chrome = it.chrome.copy(remote = false)) }
    lists.close()
    insertion.cancel()
    looks.flush()
    val closeAndLeave = {
      close(quiet = false)
      emit(after)
    }
    viewModelScope.launchReporting(Log, "Could not eject the tape", onFailure = closeAndLeave) {
      deck.eject()
      closeAndLeave()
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

  private fun fail(error: MediaError? = null) =
    updateState { it.copy(load = it.load.copy(failed = true, failure = error)).withTakeover() }

  private fun State.withTakeover(
    phase: DeckPhase? =
      this@PlayerModel
        .deck.state.value.phase,
  ): State = copy(load = gate.cover(load, phase, lifecycle.leaving))

  private fun onTransport(transport: Transport) {
    val id = tapeId
    analytics.onTransport(transport)
    if (transport == Transport.Playing && id != null && !markedPlayed) {
      markedPlayed = true
      val videos = state.value.tape.videos
      appScope.launchReporting(Log, "Could not mark the tape played") {
        markPlayed(id) { first -> analytics.tapePlayed(first = first, videos = videos) }
      }
    }
    chrome.showOsd(transport)
  }

  private fun close(quiet: Boolean = true) {
    if (lifecycle == PlayerLifecycle.Closed) return
    lifecycle = PlayerLifecycle.Closed
    // The sitting ends here, however the player was left: an eject, Back or the screen going.
    analytics.sittingEnded()
    if (quiet) feedback.quiet()
    session.close()
  }

  /**
   * Everything the player shows, in one value per part of it. Each helper changes only the parts it
   * owns, and a change that spans parts is one update, so the screen never sees half of it.
   */
  @Immutable
  internal data class State(
    val deck: PlayerDeckState = PlayerDeckState(),
    val tape: PlayerTapeState = PlayerTapeState(),
    val look: VhsLook = VhsLook(),
    val osd: PlayerOsdState = PlayerOsdState(),
    val chrome: PlayerChromeState = PlayerChromeState(),
    val load: PlayerLoadState = PlayerLoadState(),
    val store: PlayerStoreState = PlayerStoreState(),
    val list: PlayerContents.State = PlayerContents.State(),
    val export: ExportState.Running? = null,
  )

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(
      tape: TapeId,
      entry: PlayerEntry,
    ): PlayerModel
  }

  internal sealed interface Event {
    data object Ejected : Event

    data class OpenTrim(
      val tape: TapeId,
      val part: PartId,
      /**
       * Null when the tape was not at the video.
       */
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
