package app.bekindrewind.feature.deck.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.DeckPhase
import app.bekindrewind.core.domain.deck.Settle
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.TapeSound
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.tape.Sleeve
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.platform.display.HideSystemBarsEffect
import app.bekindrewind.core.platform.display.LockOrientationEffect
import app.bekindrewind.core.platform.display.PaleSystemBarIconsEffect
import app.bekindrewind.core.platform.display.ScreenOrientation
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.PictureScale
import app.bekindrewind.core.platform.media.TapePicture
import app.bekindrewind.feature.deck.ui.components.FullscreenPlayer
import app.bekindrewind.feature.deck.ui.components.LandscapePlayer
import app.bekindrewind.feature.deck.ui.components.Panel
import app.bekindrewind.feature.deck.ui.components.PictureControlsSheet
import app.bekindrewind.feature.deck.ui.components.PortraitPlayer
import app.bekindrewind.feature.deck.ui.components.Tube
import app.bekindrewind.feature.deck.ui.components.WaitPanel
import app.bekindrewind.feature.deck.ui.components.pictureNoise
import app.bekindrewind.feature.deck.ui.components.rememberDeckKeys
import app.bekindrewind.feature.deck.ui.components.rememberFlap
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_eject
import app.bekindrewind.resources.deck_readout_empty
import app.bekindrewind.resources.deck_status
import app.bekindrewind.resources.player_error_no_space
import app.bekindrewind.resources.player_error_retry
import app.bekindrewind.resources.player_error_title
import app.bekindrewind.resources.player_untitled
import app.bekindrewind.ui.components.date
import app.bekindrewind.ui.components.osd
import app.bekindrewind.ui.components.takeover.TakeoverStage
import app.bekindrewind.ui.components.takeover.TakeoverTape
import app.bekindrewind.ui.components.takeover.TapeTakeover
import app.bekindrewind.ui.components.toTapeDate
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Dialog
import app.bekindrewind.ui.ktx.rememberPhaseProgress
import app.bekindrewind.ui.locals.LocalAppNavigator
import app.bekindrewind.ui.locals.LocalReducedMotion
import app.bekindrewind.ui.navigation.PlayerEntry
import app.bekindrewind.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration

private val NoProgress = { 0f }

@Composable
internal fun PlayerScreen(
  tape: TapeId,
  entry: PlayerEntry,
  model: PlayerModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  remember(model) { model.begin(entry) }
  val state by model.collectAsState()
  val played = model.played.collectAsState()
  val playedFraction = remember(played) { { played.value } }
  val origin = remember { navigator.takePlayerOrigin() }
  var deckBounds by remember { mutableStateOf<Rect?>(null) }
  val takeover = state.takeover
  val startedAt = state.takeoverStartedAt
  val steady = takeover == TakeoverStage.Seating && state.phase == null
  val elapsed = remember(startedAt) { startedAt?.elapsedNow() ?: Duration.ZERO }
  val length = state.phase?.length ?: takeover?.length ?: Duration.ZERO
  val running = rememberPhaseProgress(startedAt, length, elapsed)
  val takeoverProgress = if (steady) NoProgress else running

  LaunchedEffect(model, tape) { model.insert(tape, entry) }
  val zone = remember { TimeZone.currentSystemDefault() }

  HandleEvents(model) { event ->
    when (event) {
      PlayerModel.Event.Ejected -> navigator.back()
      is PlayerModel.Event.OpenLabelMaker -> navigator.toLabelMaker(event.tape)
      is PlayerModel.Event.OpenExport -> navigator.toExport(event.tape)
    }
  }
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.background() }
  LifecycleEventEffect(Lifecycle.Event.ON_START) { model.foreground() }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    onBackCompleted = model::back,
  )
  LockOrientationEffect(
    when {
      !state.fullscreen -> null
      state.shownAspect < 1f -> ScreenOrientation.Portrait
      else -> ScreenOrientation.Landscape
    },
  )

  HideSystemBarsEffect(state.fullscreen)
  PaleSystemBarIconsEffect()

  val dispatcher =
    rememberDispatcher<PlayerAction> { action ->
      when (action) {
        is PlayerAction.Press -> model.press(action.button)
        is PlayerAction.Hold -> model.hold(action.button, action.held)
        is PlayerAction.Fullscreen -> model.fullscreen(action.on)
        PlayerAction.Touch -> model.touch()
        PlayerAction.Display -> model.toggleDisplay()
        PlayerAction.FlashDisplay -> model.flashOsd()
        is PlayerAction.PictureControls -> model.pictureControls(action.open)
        is PlayerAction.SetWear -> model.setWear(action.wear)
        is PlayerAction.SetTapeSpeed -> model.setTapeSpeed(action.speed)
        is PlayerAction.SetTracking -> model.setTracking(action.tracking)
        is PlayerAction.SetShape -> model.setShape(action.shape)
        is PlayerAction.SetSound -> model.setSound(action.sound)
        is PlayerAction.SetTvGlass -> model.setTvGlass(action.on)
        PlayerAction.ResetLook -> model.resetLook()
        PlayerAction.Rename -> model.rename()
        PlayerAction.Export -> model.export()
        PlayerAction.ExportProgress -> model.exportProgress()
        PlayerAction.Eject -> model.eject()
        PlayerAction.Retry -> model.retry()
        PlayerAction.CancelWait -> model.cancelWait()
        PlayerAction.SkipTakeover -> model.skipTakeover()
      }
    }

  PlayerScreen(
    transport = state.transport,
    counter = state.counter,
    phase = state.phase,
    played = playedFraction,
    runtime = state.duration,
    tapeSpeed = state.look.tapeSpeed,
    wear = state.look.wear,
    tvGlass = state.look.tvGlass,
    tracking = state.look.tracking,
    trackingShown = state.trackingShown,
    shape = state.look.shape,
    sound = state.look.sound,
    pictureControls = state.pictureControls,
    osdVisible = state.osdShown,
    displayAlways = state.osdAlways,
    speedShown = state.speedShown,
    frameShown = state.frameShown,
    pending = state.pending,
    searchRate = state.searchRate,
    settle = state.settle,
    settleLength = state.settleLength,
    settleStartedAt = state.settleStartedAt,
    failed = state.failed,
    failure = state.failure,
    wait = state.wait,
    pictureAspect = state.shownAspect,
    fullscreen = state.fullscreen,
    controlsVisible = state.controlsVisible,
    sleeve = state.sleeve,
    tapeName = state.name ?: state.madeAt?.toTapeDate(zone)?.date(),
    exportFraction = state.export?.fraction,
    takeover = takeover,
    takeoverProgress = takeoverProgress,
    takeoverPicture = state.picture,
    takeoverOrigin = origin,
    afterConversion = entry == PlayerEntry.NewTape,
    reducedMotion = LocalReducedMotion.current,
    deckBounds = deckBounds,
    onDeckBounds = { deckBounds = it },
    picture = { modifier -> TapePicture(model.picture, state.shownAspect, modifier, PictureScale.Fit) },
    dispatcher = dispatcher,
  )
}

/**
 * The three layouts of design-system.md section 8. The television is upright or on its side with
 * the space it is given, and fullscreen is chosen by the user.
 *
 * [picture] is the live picture. It is a slot so the screen can be shown with no player.
 */
@Composable
internal fun PlayerScreen(
  transport: Transport,
  counter: Duration,
  phase: DeckPhase?,
  played: () -> Float,
  runtime: Duration,
  tapeSpeed: TapeSpeed,
  wear: Float,
  tvGlass: Boolean,
  tracking: Float,
  trackingShown: Boolean,
  shape: PictureShape,
  sound: TapeSound,
  pictureControls: Boolean,
  osdVisible: Boolean,
  displayAlways: Boolean,
  speedShown: Boolean,
  frameShown: Boolean,
  pending: DeckButton?,
  searchRate: Float?,
  settle: Settle?,
  settleLength: Duration,
  settleStartedAt: ComparableTimeMark?,
  failed: Boolean,
  failure: MediaError?,
  wait: PlayerWait?,
  pictureAspect: Float,
  fullscreen: Boolean,
  controlsVisible: Boolean,
  sleeve: Sleeve,
  tapeName: String?,
  exportFraction: Float?,
  takeover: TakeoverStage?,
  takeoverProgress: () -> Float,
  takeoverPicture: ImageBitmap?,
  takeoverOrigin: Rect?,
  afterConversion: Boolean,
  reducedMotion: Boolean,
  deckBounds: Rect?,
  onDeckBounds: (Rect) -> Unit,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  val loaded = transport != Transport.Empty && transport != Transport.Loading
  val readout = if (loaded) counter.toCounter() else stringResource(Res.string.deck_readout_empty)
  val tube =
    Tube(
      transport = transport,
      loaded = loaded,
      failed = failed,
      readout = readout,
      tapeSpeed = tapeSpeed,
      osdVisible = osdVisible,
      displayAlways = displayAlways,
      speedShown = speedShown,
      frameShown = frameShown,
      searchRate = searchRate,
      settle = settle,
      settleLength = settleLength,
      settleStartedAt = settleStartedAt,
      tracking = tracking,
      trackingShown = trackingShown,
      wear = wear,
      noise = pictureNoise(transport, searchRate, settle),
    )
  val panel =
    Panel(
      name = tapeName ?: stringResource(Res.string.player_untitled),
      sleeve = sleeve,
      readout = readout,
      deckReadout = phase?.step?.readout?.let { stringResource(it) } ?: readout,
      deckStatus =
        transport.osd?.let {
          stringResource(Res.string.deck_status, stringResource(it), stringResource(tapeSpeed.osd))
        },
      transport = transport,
      pending = pending,
      loaded = loaded,
      exportFraction = exportFraction,
      flap = rememberFlap(transport, phase),
      played = played,
      runtime = runtime,
      onDeckBounds = onDeckBounds,
    )

  // The picture is one node that moves between the layouts, so changing layout does not rebuild
  // the platform surface under it.
  val currentPicture by rememberUpdatedState(picture)
  val movingPicture = remember { movableContentOf<Modifier> { currentPicture(it) } }

  BoxWithConstraints(modifier.fillMaxSize()) {
    when {
      fullscreen -> FullscreenPlayer(tube, panel, pictureAspect, controlsVisible, movingPicture, dispatcher)
      maxWidth > maxHeight -> LandscapePlayer(tube, panel, movingPicture, dispatcher)
      else -> PortraitPlayer(tube, panel, movingPicture, dispatcher)
    }
    if (takeover != null) {
      TapeTakeover(
        stage = takeover,
        progress = takeoverProgress,
        tape = TakeoverTape(panel.name, sleeve.color, takeoverPicture),
        origin = takeoverOrigin,
        deckBounds = deckBounds,
        reducedMotion = reducedMotion,
        onSkip = dispatcher.rememberRelay(PlayerAction.SkipTakeover),
        afterConversion = afterConversion,
        deckStatus = panel.deckStatus,
        deckKeys = rememberDeckKeys(panel, dispatcher),
      )
    }
    if (wait != null) WaitPanel(wait, dispatcher, Modifier.align(Alignment.BottomCenter))
  }

  PictureControlsSheet(
    visible = pictureControls,
    tvGlass = tvGlass,
    shape = shape,
    sound = sound,
    dispatcher = dispatcher,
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
