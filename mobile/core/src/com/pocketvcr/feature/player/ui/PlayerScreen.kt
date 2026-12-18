package com.pocketvcr.feature.player.ui

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.PackChoice
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.platform.display.HideSystemBarsEffect
import com.pocketvcr.core.platform.display.LockOrientationEffect
import com.pocketvcr.core.platform.display.PaleSystemBarIconsEffect
import com.pocketvcr.core.platform.display.ScreenOrientation
import com.pocketvcr.core.platform.media.PictureScale
import com.pocketvcr.core.platform.media.TapePicture
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.overlay.Dialog
import com.pocketvcr.designsystem.kit.overlay.rememberPanelAnchor
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.motion.rememberPhaseProgress
import com.pocketvcr.designsystem.window.LocalWindowClass
import com.pocketvcr.feature.player.ui.components.DeckPanel
import com.pocketvcr.feature.player.ui.components.PictureControlsSheet
import com.pocketvcr.feature.player.ui.components.PlayerArrival
import com.pocketvcr.feature.player.ui.components.PlayerOsd
import com.pocketvcr.feature.player.ui.components.PlayerTube
import com.pocketvcr.feature.player.ui.components.RemotePanel
import com.pocketvcr.feature.player.ui.components.pictureNoise
import com.pocketvcr.feature.player.ui.components.rememberMechanismPose
import com.pocketvcr.feature.player.ui.components.rememberPlayerPieces
import com.pocketvcr.feature.player.ui.components.rememberRemoteControls
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.PlayerEntry
import com.pocketvcr.navigation.TrimOrigin
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_eject
import com.pocketvcr.resources.deck_readout_empty
import com.pocketvcr.resources.deck_status
import com.pocketvcr.resources.player_error_no_space
import com.pocketvcr.resources.player_error_retry
import com.pocketvcr.resources.player_error_title
import com.pocketvcr.resources.player_untitled
import com.pocketvcr.ui.contents.ContentsSheet
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.osd
import com.pocketvcr.ui.copy.stamp
import com.pocketvcr.ui.copy.timecodeFrame
import com.pocketvcr.ui.copy.toCounter
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.locals.LocalPlayerOrigin
import com.pocketvcr.ui.takeover.TakeoverMechanism
import com.pocketvcr.ui.takeover.TakeoverStage
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

private val NoProgress = { 0f }

@Composable
internal fun PlayerScreen(
  tape: TapeId,
  entry: PlayerEntry,
  navigator: AppNavigator,
  model: PlayerModel = assistedMetroViewModel<PlayerModel, PlayerModel.Factory> { create(tape, entry) },
) {
  val state by model.collectAsState()
  val played = model.played.collectAsState()
  val playedFraction = remember(played) { { played.value } }
  val playerOrigin = LocalPlayerOrigin.current
  val origin = remember { playerOrigin.take(tape) }
  // The deck's bounds move with every frame of a scroll, so they are held as state that only the
  // takeover reads, while it lays out and draws.
  val deckBounds = remember { mutableStateOf<Rect?>(null) }
  val onDeckBounds = remember(deckBounds) { { bounds: Rect -> deckBounds.value = bounds } }
  val deckBoundsProvider = remember(deckBounds) { { deckBounds.value } }
  val takeover = state.load.takeover
  val startedAt = state.load.takeoverStartedAt
  val steady = takeover == TakeoverStage.Seating && state.deck.phase == null
  val elapsed = remember(startedAt) { startedAt?.elapsedNow() ?: Duration.ZERO }
  val length = state.deck.phase?.length ?: takeover?.length ?: Duration.ZERO
  val running = rememberPhaseProgress(startedAt, length, elapsed)
  val takeoverProgress = if (steady) NoProgress else running
  val reducedMotion = LocalReducedMotion.current
  // The television is the player's own, so the last step of the takeover moves it and not a copy.
  val arrival =
    remember(takeover, takeoverProgress, reducedMotion) {
      if (takeover == null) {
        PlayerArrival.Settled
      } else {
        PlayerArrival(
          televisionRaise = { TakeoverMechanism.televisionRaise(takeover, takeoverProgress(), reducedMotion) },
          chromeAlpha = { TakeoverMechanism.chromeAlpha(takeover, takeoverProgress(), reducedMotion) },
          loadingBar = { TakeoverMechanism.loadingBar(takeover, takeoverProgress()) },
        )
      }
    }
  val televisionLanded by
    remember(takeover, takeoverProgress) {
      derivedStateOf { takeover == null || TakeoverMechanism.televisionOn(takeover, takeoverProgress()) }
    }
  val wound = rememberTakeoverWound(state.load.wait?.fraction)

  val zone = remember { TimeZone.currentSystemDefault() }

  HandleEvents(model) { event ->
    when (event) {
      PlayerModel.Event.Ejected -> navigator.back()
      is PlayerModel.Event.OpenTrim -> navigator.toTrim(event.tape, event.part, event.at, TrimOrigin.Player)
      is PlayerModel.Event.OpenLabelMaker -> navigator.toLabelMaker(event.tape)
      is PlayerModel.Event.OpenExport -> navigator.toExport(event.tape)
      is PlayerModel.Event.OpenPack -> navigator.toPack(event.pack)
    }
  }
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.background() }
  LifecycleEventEffect(Lifecycle.Event.ON_START) { model.foreground() }
  // A screen pushed over the player takes it out of the composition once it has gone, and puts it back on the way back.
  DisposableEffect(model) {
    model.shown()
    onDispose { model.hidden() }
  }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    onBackCompleted = model::back,
  )
  LockOrientationEffect(
    when {
      !state.chrome.fullscreen -> null
      state.shownAspect < 1f -> ScreenOrientation.Portrait
      else -> ScreenOrientation.Landscape
    },
  )

  HideSystemBarsEffect(state.chrome.fullscreen)
  PaleSystemBarIconsEffect()

  val dispatcher =
    rememberDispatcher<PlayerAction> { action ->
      when (action) {
        is PlayerAction.Press -> model.press(action.button)
        is PlayerAction.Index -> model.index(action.forward)
        is PlayerAction.Hold -> model.hold(action.button, action.held)
        is PlayerAction.Fullscreen -> model.fullscreen(action.on)
        PlayerAction.Touch -> model.touch()
        PlayerAction.Display -> model.toggleDisplay()
        PlayerAction.Zoom -> model.toggleZoom()
        is PlayerAction.Stand -> model.stand(action.tall)
        PlayerAction.FlashDisplay -> model.flashOsd()
        PlayerAction.SkipIdent -> model.skipIdent()
        is PlayerAction.PictureControls -> model.pictureControls(action.open)
        is PlayerAction.Remote -> model.remote(action.open)
        is PlayerAction.SetWear -> model.setWear(action.wear)
        is PlayerAction.SetTapeSpeed -> model.setTapeSpeed(action.speed)
        is PlayerAction.SetDateStamp -> model.setDateStamp(action.on)
        is PlayerAction.SetTracking -> model.setTracking(action.tracking)
        is PlayerAction.SetShape -> model.setShape(action.shape)
        is PlayerAction.SlidePicture -> model.slidePicture(action.by)
        PlayerAction.SlideEnded -> model.slideEnded()
        is PlayerAction.SetFormat -> model.setFormat(action.format)
        is PlayerAction.SetDeck -> model.setDeck(action.deck)
        is PlayerAction.SetTvGlass -> model.setTvGlass(action.on)
        is PlayerAction.SetTapeHiss -> model.setTapeHiss(action.on)
        PlayerAction.ResetLook -> model.resetLook()
        PlayerAction.Rename -> model.rename()
        PlayerAction.Export -> model.export()
        PlayerAction.ExportProgress -> model.exportProgress()
        PlayerAction.Eject -> model.eject()
        is PlayerAction.OpenList -> model.list(action.open)
        is PlayerAction.ChoosePart -> model.choose(action.part)
        is PlayerAction.TrimPart -> model.trim(action.part)
        PlayerAction.Retry -> model.retry()
        PlayerAction.CancelWait -> model.cancelWait()
        PlayerAction.SkipTakeover -> model.skipTakeover()
        is PlayerAction.TubeSwitched -> model.tubeSwitched(action.on)
      }
    }

  val transport = state.deck.transport
  val loaded = transport.loaded
  val tubeOn = (transport != Transport.Empty || state.load.failed) && televisionLanded
  TubeSwitchEffect(tubeOn) { dispatcher(PlayerAction.TubeSwitched(it)) }
  // The counter is read through these by the two displays alone, so a count recomposes nothing else.
  val counter by rememberUpdatedState(
    if (loaded) state.deck.counter.toCounter() else stringResource(Res.string.deck_readout_empty),
  )
  val readout = remember { { counter } }
  val counted by rememberUpdatedState(state.deck.counter)
  val tapeAt = remember { { counted } }
  val mechanismReadout by rememberUpdatedState(
    state.deck.phase
      ?.step
      ?.readout
      ?.let { stringResource(it) },
  )
  val deckReadout = remember { { mechanismReadout ?: counter } }
  val shownAspect = state.shownAspect
  val runtime = state.deck.duration
  val frame = remember(played, runtime) { { timecodeFrame(played.value, runtime) } }

  PlayerScreen(
    tube =
      PlayerTube(
        transport = transport,
        on = tubeOn,
        loaded = loaded,
        failed = state.load.failed,
        frameShown = state.deck.frameShown,
        pictureAway = state.deck.pictureAway,
        settle = state.deck.settle,
        settleLength = state.deck.settleLength,
        settleStartedAt = state.deck.settleStartedAt,
        noise = pictureNoise(transport, state.deck.searchRate, state.deck.settle),
        slide = state.slide,
        zoom = state.zoomKey,
        // The logo holds at its start until the takeover has gone and the television can be seen.
        ident = state.load.ident,
        identStartedAt = state.load.identStartedAt,
      ),
    osd =
      PlayerOsd(
        readout = readout,
        tapeSpeed = state.look.tapeSpeed,
        format = state.look.format,
        visible = state.osdShown,
        displayAlways = state.osd.always,
        speedShown = state.osd.speedShown,
        searchRate = state.deck.searchRate,
        indexing = state.deck.indexTarget,
        tracking = state.look.tracking,
        trackingShown = state.osd.trackingShown,
        stamp =
          state.tape.madeAt
            ?.takeIf { state.osd.dateStamp }
            ?.toTapeDate(zone)
            ?.stamp(),
        frame = frame,
        zoomShown = state.chrome.zoomShown,
        zoomOn = state.chrome.zoom,
      ),
    panel =
      DeckPanel(
        name =
          state.tape.name ?: state.tape.madeAt
            ?.toTapeDate(zone)
            ?.date() ?: stringResource(Res.string.player_untitled),
        sleeve = state.tape.sleeve,
        deckReadout = deckReadout,
        deckStatus =
          indexWord(transport, state.deck.indexTarget)?.let { stringResource(it.first, it.second) }
            ?: transport.osd?.let {
              stringResource(Res.string.deck_status, stringResource(it), stringResource(state.look.tapeSpeed.osd))
            },
        transport = transport,
        pending = state.deck.pending,
        loaded = loaded,
        exportFraction = state.export?.fraction,
        mechanism = rememberMechanismPose(transport, state.deck.phase),
        played = playedFraction,
        runtime = state.deck.duration,
        listTab = state.listTab,
        onDeckBounds = onDeckBounds,
      ),
    look = state.look,
    formats = state.formats,
    deck = state.store.deck,
    decks = state.decks,
    remote = state.chrome.remote,
    remoteIndex = state.remoteIndex,
    dateStamp = state.osd.dateStamp,
    arrival = arrival,
    takeover =
      takeover?.let {
        PlayerTakeover(
          stage = it,
          progress = takeoverProgress,
          origin = origin,
          reducedMotion = reducedMotion,
          deckBounds = deckBoundsProvider,
          wound = wound,
        )
      },
    wait = state.load.wait,
    failed = state.load.failed,
    failure = state.load.failure,
    pictureAspect = state.shownAspect,
    shapedAspect = state.shapedAspect,
    televisionLanded = televisionLanded,
    fullscreen = state.chrome.fullscreen,
    controlsVisible = state.chrome.controlsVisible,
    pictureControls = state.chrome.pictureControls,
    list =
      PlayerList(
        visible = state.list.listed,
        entries = state.list.rows,
        pictures = state.list.pictures,
        running = state.deck.duration,
        playing = state.playingPart,
        at = tapeAt,
      ),
    picture = { modifier -> TapePicture(model.picture, shownAspect, modifier, PictureScale.Fit) },
    dispatcher = dispatcher,
  )
}

@Composable
internal fun PlayerScreen(
  tube: PlayerTube,
  osd: PlayerOsd,
  panel: DeckPanel,
  look: VhsLook,
  formats: List<PackChoice<TapeFormat>>,
  deck: DeckStyle,
  decks: List<PackChoice<DeckStyle>>,
  remote: Boolean,
  remoteIndex: RemoteIndex,
  arrival: PlayerArrival,
  takeover: PlayerTakeover?,
  wait: PlayerWait?,
  failed: Boolean,
  failure: MediaError?,
  pictureAspect: Float,
  fullscreen: Boolean,
  controlsVisible: Boolean,
  pictureControls: Boolean,
  list: PlayerList,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
  dateStamp: Boolean = true,
  shapedAspect: Float = pictureAspect,
  /**
   * The television rises lying wide and tips once it is down.
   */
  televisionLanded: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val remotePanel =
    RemotePanel(
      rememberRemoteControls(
        look,
        enabled = tube.loaded,
        index = remoteIndex,
        dispatcher = dispatcher,
        dateStamp = dateStamp,
        displayAlways = osd.displayAlways,
        zoom = tube.zoom,
      ),
      remote,
    )
  val window = LocalWindowClass.current
  val controls = rememberPanelAnchor()

  val pieces = rememberPlayerPieces(tube, osd, panel, arrival, picture, dispatcher)
  PlayerLayoutHost(
    tube = tube,
    osd = osd,
    panel = panel,
    remote = remotePanel,
    arrival = arrival,
    takeover = takeover,
    wait = wait,
    pictureAspect = pictureAspect,
    shapedAspect = shapedAspect,
    televisionLanded = televisionLanded,
    fullscreen = fullscreen,
    controlsVisible = controlsVisible,
    window = window,
    pieces = pieces,
    controls = controls,
    dispatcher = dispatcher,
    modifier = modifier,
  )

  PictureControlsSheet(
    visible = pictureControls,
    tvGlass = look.tvGlass,
    tapeHiss = look.tapeHiss,
    shape = look.shape,
    format = look.format,
    formats = formats,
    deck = deck,
    decks = decks,
    anchor = controls,
    dispatcher = dispatcher,
  )

  ContentsSheet(
    visible = list.visible,
    entries = list.entries,
    pictures = list.pictures,
    running = list.running,
    playing = list.playing,
    at = list.at,
    zone = remember { TimeZone.currentSystemDefault() },
    onChoose = { dispatcher(PlayerAction.ChoosePart(it)) },
    onTrim = { dispatcher(PlayerAction.TrimPart(it)) },
    onDismiss = dispatcher.rememberRelay(PlayerAction.OpenList(false)),
  )

  Dialog(
    visible = failed,
    onDismiss = dispatcher.rememberRelay(PlayerAction.Eject),
    title = stringResource(Res.string.player_error_title),
    body = if (failure == MediaError.NoSpace) stringResource(Res.string.player_error_no_space) else null,
  ) {
    Button(
      text = Res.string.action_eject,
      onClick = dispatcher.rememberRelay(PlayerAction.Eject),
      variant = ButtonVariant.Outline,
    )
    Button(
      text = Res.string.player_error_retry,
      onClick = dispatcher.rememberRelay(PlayerAction.Retry),
    )
  }
}
