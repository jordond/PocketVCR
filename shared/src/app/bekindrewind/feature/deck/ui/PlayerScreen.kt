package app.bekindrewind.feature.deck.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.TapeSound
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.tape.Sleeve
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.platform.display.HideSystemBarsEffect
import app.bekindrewind.core.platform.display.LockOrientationEffect
import app.bekindrewind.core.platform.display.ScreenOrientation
import app.bekindrewind.core.platform.media.PictureScale
import app.bekindrewind.core.platform.media.TapePicture
import app.bekindrewind.feature.deck.ui.components.FullscreenPlayer
import app.bekindrewind.feature.deck.ui.components.LandscapePlayer
import app.bekindrewind.feature.deck.ui.components.Panel
import app.bekindrewind.feature.deck.ui.components.PictureControlsSheet
import app.bekindrewind.feature.deck.ui.components.PortraitPlayer
import app.bekindrewind.feature.deck.ui.components.Tube
import app.bekindrewind.feature.deck.ui.components.pictureNoise
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_eject
import app.bekindrewind.resources.deck_readout_empty
import app.bekindrewind.resources.player_error_retry
import app.bekindrewind.resources.player_error_title
import app.bekindrewind.resources.player_untitled
import app.bekindrewind.ui.components.date
import app.bekindrewind.ui.components.toTapeDate
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Dialog
import app.bekindrewind.ui.locals.LocalAppNavigator
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

@Composable
internal fun PlayerScreen(
  tape: TapeId,
  model: PlayerModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()

  LaunchedEffect(model, tape) { model.insert(tape) }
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

  val dispatcher =
    rememberDispatcher<PlayerAction> { action ->
      when (action) {
        is PlayerAction.Press -> model.press(action.button)
        is PlayerAction.Hold -> model.hold(action.button, action.held)
        is PlayerAction.Fullscreen -> model.fullscreen(action.on)
        PlayerAction.Touch -> model.showControls()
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
      }
    }

  PlayerScreen(
    transport = state.transport,
    counter = state.counter,
    tapeSpeed = state.look.tapeSpeed,
    wear = state.look.wear,
    tvGlass = state.look.tvGlass,
    tracking = state.look.tracking,
    trackingShown = state.trackingShown,
    shape = state.look.shape,
    sound = state.look.sound,
    pictureControls = state.pictureControls,
    osdVisible = state.osdVisible,
    pending = state.pending,
    searchRate = state.searchRate,
    settling = state.settling,
    failed = state.failed,
    rewindReminder = state.rewindReminder,
    pictureAspect = state.shownAspect,
    fullscreen = state.fullscreen,
    controlsVisible = state.controlsVisible,
    sleeve = state.sleeve,
    tapeName = state.name ?: state.madeAt?.toTapeDate(zone)?.date(),
    exportFraction = state.export?.fraction,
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
  tapeSpeed: TapeSpeed,
  wear: Float,
  tvGlass: Boolean,
  tracking: Float,
  trackingShown: Boolean,
  shape: PictureShape,
  sound: TapeSound,
  pictureControls: Boolean,
  osdVisible: Boolean,
  pending: DeckButton?,
  searchRate: Float?,
  settling: Boolean,
  failed: Boolean,
  rewindReminder: Boolean,
  pictureAspect: Float,
  fullscreen: Boolean,
  controlsVisible: Boolean,
  sleeve: Sleeve,
  tapeName: String?,
  exportFraction: Float?,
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
      tracking = tracking.takeIf { trackingShown },
      noise = pictureNoise(transport, searchRate, settling),
    )
  val panel =
    Panel(
      name = tapeName ?: stringResource(Res.string.player_untitled),
      sleeve = sleeve,
      readout = readout,
      transport = transport,
      pending = pending,
      rewindReminder = rewindReminder,
      loaded = loaded,
      exportFraction = exportFraction,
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
  }

  PictureControlsSheet(
    visible = pictureControls,
    wear = wear,
    tapeSpeed = tapeSpeed,
    tvGlass = tvGlass,
    tracking = tracking,
    shape = shape,
    sound = sound,
    dispatcher = dispatcher,
  )

  Dialog(
    visible = failed,
    onDismiss = dispatcher.rememberRelay(PlayerAction.Eject),
    title = stringResource(Res.string.player_error_title),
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
