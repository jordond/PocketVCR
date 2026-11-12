package app.bekindrewind.feature.deck.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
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
import app.bekindrewind.feature.deck.ui.components.PictureControlsSheet
import app.bekindrewind.feature.deck.ui.components.PlayerHeader
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_eject
import app.bekindrewind.resources.action_exit_fullscreen
import app.bekindrewind.resources.action_fullscreen
import app.bekindrewind.resources.action_picture_controls
import app.bekindrewind.resources.action_rename
import app.bekindrewind.resources.deck_readout_empty
import app.bekindrewind.resources.osd_no_signal
import app.bekindrewind.resources.osd_tracking
import app.bekindrewind.resources.player_error_retry
import app.bekindrewind.resources.player_error_title
import app.bekindrewind.resources.player_export
import app.bekindrewind.resources.player_now_playing
import app.bekindrewind.resources.player_rewind_reminder
import app.bekindrewind.resources.player_untitled
import app.bekindrewind.ui.components.BlueScreen
import app.bekindrewind.ui.components.Deck
import app.bekindrewind.ui.components.DeckTape
import app.bekindrewind.ui.components.ExportTag
import app.bekindrewind.ui.components.NoiseBarOverlay
import app.bekindrewind.ui.components.NoiseBars
import app.bekindrewind.ui.components.OsdOverlay
import app.bekindrewind.ui.components.Television
import app.bekindrewind.ui.components.TelevisionArrangement
import app.bekindrewind.ui.components.TransportBar
import app.bekindrewind.ui.components.TransportBarArrangement
import app.bekindrewind.ui.components.date
import app.bekindrewind.ui.components.osd
import app.bekindrewind.ui.components.toTapeDate
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Dialog
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.kit.Sticker
import app.bekindrewind.ui.kit.StickerSize
import app.bekindrewind.ui.kit.Tag
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.locals.LocalAppNavigator
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.color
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

/** What the television's tube shows. */
@Immutable
private data class Tube(
  val transport: Transport,
  val loaded: Boolean,
  val failed: Boolean,
  val readout: String,
  val tapeSpeed: TapeSpeed,
  val osdVisible: Boolean,
  /** The tracking control's place while it is being moved, which the display then shows. */
  val tracking: Float?,
  val noise: NoiseBars?,
)

/**
 * The noise a 2-head deck lays over its picture: a scramble while the servo re-locks, the bars of
 * picture search, and the one bar of pause.
 */
private fun pictureNoise(
  transport: Transport,
  searchRate: Float?,
  settling: Boolean,
): NoiseBars? =
  when {
    !transport.showsPicture -> null
    settling -> NoiseBars.Scramble
    transport.searching -> searchRate?.let(NoiseBars::search)
    transport == Transport.Paused -> NoiseBars.Pause
    else -> null
  }

/** What the deck and the controls around it show. */
@Immutable
private data class Panel(
  val name: String,
  val sleeve: Sleeve,
  val readout: String,
  val transport: Transport,
  val pending: DeckButton?,
  val rewindReminder: Boolean,
  val loaded: Boolean,
  val exportFraction: Float?,
)

@Composable
private fun PortraitPlayer(
  tube: Tube,
  panel: Panel,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
) {
  Ground(Ground.Night, modifier = Modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .safeDrawingPadding()
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      PlayerHeader(panel.name, panel.exportFraction, panel.loaded, dispatcher)
      PlayerTelevision(
        tube = tube,
        arrangement = TelevisionArrangement.Portrait,
        picture = picture,
        dispatcher = dispatcher,
        modifier = Modifier.fillMaxWidth(),
      )
      DeckAndControls(panel, compact = false, dispatcher = dispatcher)
    }
  }
}

@Composable
private fun LandscapePlayer(
  tube: Tube,
  panel: Panel,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
) {
  Ground(Ground.Night, modifier = Modifier.fillMaxSize()) {
    Row(
      modifier =
        Modifier
          .fillMaxSize()
          .safeDrawingPadding()
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.sm),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
    ) {
      Box(
        modifier = Modifier.weight(1f).fillMaxHeight().padding(bottom = Theme.elevation.lg),
        contentAlignment = Alignment.Center,
      ) {
        PlayerTelevision(
          tube = tube,
          arrangement = TelevisionArrangement.Landscape,
          picture = picture,
          dispatcher = dispatcher,
          modifier = Modifier.fillMaxHeight(),
        )
      }
      Column(
        modifier =
          Modifier
            .width(Theme.sizes.playerSidePanel)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm, Alignment.CenterVertically),
      ) {
        PlayerHeader(panel.name, panel.exportFraction, panel.loaded, dispatcher)
        DeckAndControls(panel, compact = true, dispatcher = dispatcher)
      }
    }
  }
}

/**
 * The picture at its own shape, as large as the display allows. The on-screen display is laid
 * over the picture and not over the display, because it belongs to the picture.
 */
@Composable
private fun FullscreenPlayer(
  tube: Tube,
  panel: Panel,
  pictureAspect: Float,
  controlsVisible: Boolean,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
) {
  Ground(Ground.Screen, modifier = Modifier.fillMaxSize()) {
    Box(Modifier.align(Alignment.Center).aspectRatio(pictureAspect)) {
      TubePicture(tube, picture)
    }
    Box(
      Modifier
        .fillMaxSize()
        .pointerInput(dispatcher) { detectTapGestures { dispatcher(PlayerAction.Touch) } },
    )
    AnimatedVisibility(
      visible = controlsVisible,
      modifier = Modifier.fillMaxSize(),
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      Box(Modifier.fillMaxSize().safeDrawingPadding().padding(Theme.spacing.md)) {
        Tag(panel.name, modifier = Modifier.align(Alignment.TopStart))
        IconButton(
          icon = Icons.ExitFullscreen,
          contentDescription = stringResource(Res.string.action_exit_fullscreen),
          onClick = dispatcher.rememberRelay(PlayerAction.Fullscreen(false)),
          modifier = Modifier.align(Alignment.TopEnd),
        )
        Transport(
          panel = panel,
          arrangement = TransportBarArrangement.Floating,
          dispatcher = dispatcher,
          modifier = Modifier.align(Alignment.BottomCenter),
        )
      }
    }
  }
}

@Composable
private fun PlayerTelevision(
  tube: Tube,
  arrangement: TelevisionArrangement,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  Television(
    modifier = modifier,
    arrangement = arrangement,
    on = tube.transport != Transport.Empty || tube.failed,
    overlay = {
      if (tube.loaded) {
        IconButton(
          icon = Icons.Fullscreen,
          contentDescription = stringResource(Res.string.action_fullscreen),
          onClick = dispatcher.rememberRelay(PlayerAction.Fullscreen(true)),
          modifier = Modifier.align(Alignment.BottomEnd).padding(Theme.spacing.sm),
        )
      }
    },
  ) {
    TubePicture(tube, picture)
  }
}

/**
 * The live picture stays in place from the moment the tape is threaded, and the blue screen is
 * drawn over it when the deck has no picture to give. Taking the picture out instead would rebuild
 * the platform surface on every stop and play.
 */
@Composable
private fun BoxScope.TubePicture(
  tube: Tube,
  picture: @Composable (Modifier) -> Unit,
) {
  if (tube.loaded) picture(Modifier.matchParentSize())
  if (!tube.transport.showsPicture || tube.failed) {
    BlueScreen(Modifier.matchParentSize())
  } else if (tube.noise != null) {
    NoiseBarOverlay(tube.noise, Modifier.matchParentSize())
  }

  val mode = tube.transport.osd
  when {
    tube.failed -> {
      OsdOverlay(Modifier.matchParentSize(), topLeft = stringResource(Res.string.osd_no_signal))
    }
    tube.tracking != null && tube.transport.showsPicture -> {
      OsdOverlay(
        modifier = Modifier.matchParentSize(),
        topLeft = stringResource(Res.string.osd_tracking),
        bottomLeft = trackingGraph(tube.tracking),
      )
    }
    tube.osdVisible && mode != null -> {
      OsdOverlay(
        modifier = Modifier.matchParentSize(),
        topLeft = stringResource(mode),
        topRight = stringResource(tube.tapeSpeed.osd),
        bottomLeft = tube.readout,
      )
    }
  }
}

@Composable
private fun DeckAndControls(
  panel: Panel,
  compact: Boolean,
  dispatcher: Dispatcher<PlayerAction>,
) {
  Box {
    Deck(
      readout = panel.readout,
      modifier = Modifier.fillMaxWidth(),
      tape = DeckTape(panel.name, panel.sleeve.color).takeIf { panel.transport != Transport.Empty },
    )
    if (panel.rewindReminder) {
      Sticker(
        text = stringResource(Res.string.player_rewind_reminder),
        modifier = Modifier.align(Alignment.CenterEnd),
        size = StickerSize.Small,
      )
    }
  }
  Transport(
    panel = panel,
    arrangement = if (compact) TransportBarArrangement.Compact else TransportBarArrangement.Open,
    dispatcher = dispatcher,
    modifier = Modifier.fillMaxWidth(),
  )
  Button(
    text = Res.string.player_export,
    onClick = dispatcher.rememberRelay(PlayerAction.Export),
    size = if (compact) ButtonSize.Medium else ButtonSize.Large,
    enabled = panel.loaded,
    fullWidth = true,
  )
  Button(
    text = Res.string.action_eject,
    onClick = dispatcher.rememberRelay(PlayerAction.Eject),
    variant = ButtonVariant.Outline,
    size = if (compact) ButtonSize.Small else ButtonSize.Medium,
    fullWidth = true,
    leadingIcon = Icons.Eject,
  )
}

@Composable
private fun Transport(
  panel: Panel,
  arrangement: TransportBarArrangement,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  TransportBar(
    onCommand = { button -> dispatcher(PlayerAction.Press(button)) },
    modifier = modifier,
    arrangement = arrangement,
    active = panel.transport.activeButton,
    pending = panel.pending?.transportButton,
    enabled = panel.transport != Transport.Empty,
    onHold = { button, held -> dispatcher(PlayerAction.Hold(button, held)) },
  )
}
