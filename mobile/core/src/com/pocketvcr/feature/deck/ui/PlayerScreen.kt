package com.pocketvcr.feature.deck.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.store.PackChoice
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.platform.display.HideSystemBarsEffect
import com.pocketvcr.core.platform.display.LockOrientationEffect
import com.pocketvcr.core.platform.display.PaleSystemBarIconsEffect
import com.pocketvcr.core.platform.display.ScreenOrientation
import com.pocketvcr.core.platform.media.PictureScale
import com.pocketvcr.core.platform.media.TapePicture
import com.pocketvcr.feature.deck.ui.components.Arrival
import com.pocketvcr.feature.deck.ui.components.FullscreenPlayer
import com.pocketvcr.feature.deck.ui.components.LandscapePlayer
import com.pocketvcr.feature.deck.ui.components.MediumPlayer
import com.pocketvcr.feature.deck.ui.components.Osd
import com.pocketvcr.feature.deck.ui.components.Panel
import com.pocketvcr.feature.deck.ui.components.PictureControlsSheet
import com.pocketvcr.feature.deck.ui.components.PlayerParts
import com.pocketvcr.feature.deck.ui.components.PortraitPlayer
import com.pocketvcr.feature.deck.ui.components.RemotePanel
import com.pocketvcr.feature.deck.ui.components.Standing
import com.pocketvcr.feature.deck.ui.components.TabletopPlayer
import com.pocketvcr.feature.deck.ui.components.Tube
import com.pocketvcr.feature.deck.ui.components.WaitPanel
import com.pocketvcr.feature.deck.ui.components.pictureNoise
import com.pocketvcr.feature.deck.ui.components.rememberDeckKeys
import com.pocketvcr.feature.deck.ui.components.rememberDeckMechanism
import com.pocketvcr.feature.deck.ui.components.rememberPlayerParts
import com.pocketvcr.feature.deck.ui.components.rememberRemoteControls
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_eject
import com.pocketvcr.resources.deck_readout_empty
import com.pocketvcr.resources.deck_status
import com.pocketvcr.resources.player_error_no_space
import com.pocketvcr.resources.player_error_retry
import com.pocketvcr.resources.player_error_title
import com.pocketvcr.resources.player_untitled
import com.pocketvcr.ui.components.LocalHardwareSet
import com.pocketvcr.ui.components.LocalStacked
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.TelevisionStance
import com.pocketvcr.ui.components.contents.ContentsEntry
import com.pocketvcr.ui.components.contents.ContentsSheet
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.osd
import com.pocketvcr.ui.components.stamp
import com.pocketvcr.ui.components.takeover.Mechanism
import com.pocketvcr.ui.components.takeover.TakeoverStage
import com.pocketvcr.ui.components.takeover.TakeoverTape
import com.pocketvcr.ui.components.takeover.TapeTakeover
import com.pocketvcr.ui.components.televisionMeasure
import com.pocketvcr.ui.components.timecodeFrame
import com.pocketvcr.ui.components.toCounter
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.kit.PanelAnchor
import com.pocketvcr.ui.kit.rememberPanelAnchor
import com.pocketvcr.ui.ktx.rememberPhaseProgress
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.locals.LocalWindowClass
import com.pocketvcr.ui.locals.WindowClass
import com.pocketvcr.ui.navigation.PlayerEntry
import com.pocketvcr.ui.navigation.TrimOrigin
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

private val NoProgress = { 0f }

@Composable
internal fun PlayerScreen(
  tape: TapeId,
  entry: PlayerEntry,
  model: PlayerModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  remember(model) { model.begin() }
  val state by model.collectAsState()
  val played = model.played.collectAsState()
  val playedFraction = remember(played) { { played.value } }
  val origin = remember { navigator.takePlayerOrigin() }
  // The deck's bounds move with every frame of a scroll, so they are held as state that only the
  // takeover reads, while it lays out and draws.
  val deckBounds = remember { mutableStateOf<Rect?>(null) }
  val onDeckBounds = remember(deckBounds) { { bounds: Rect -> deckBounds.value = bounds } }
  val deckBoundsProvider = remember(deckBounds) { { deckBounds.value } }
  val takeover = state.takeover
  val startedAt = state.takeoverStartedAt
  val steady = takeover == TakeoverStage.Seating && state.phase == null
  val elapsed = remember(startedAt) { startedAt?.elapsedNow() ?: Duration.ZERO }
  val length = state.phase?.length ?: takeover?.length ?: Duration.ZERO
  val running = rememberPhaseProgress(startedAt, length, elapsed)
  val takeoverProgress = if (steady) NoProgress else running
  val reducedMotion = LocalReducedMotion.current
  // The television is the player's own, so the last step of the takeover moves it and not a copy.
  val arrival =
    remember(takeover, takeoverProgress, reducedMotion) {
      if (takeover == null) {
        Arrival.Settled
      } else {
        Arrival(
          televisionRaise = { Mechanism.televisionRaise(takeover, takeoverProgress(), reducedMotion) },
          chromeAlpha = { Mechanism.chromeAlpha(takeover, takeoverProgress(), reducedMotion) },
          loadingBar = { Mechanism.loadingBar(takeover, takeoverProgress()) },
        )
      }
    }
  val televisionLanded by
    remember(takeover, takeoverProgress) {
      derivedStateOf { takeover == null || Mechanism.televisionOn(takeover, takeoverProgress()) }
    }
  val wound = rememberWound(state.wait?.fraction)

  LaunchedEffect(model, tape) { model.insert(tape, entry) }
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
        is PlayerAction.SetTvGlass -> model.setTvGlass(action.on)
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

  val transport = state.transport
  val loaded = transport.loaded
  val tubeOn = (transport != Transport.Empty || state.failed) && televisionLanded
  TubeSwitchEffect(tubeOn) { dispatcher(PlayerAction.TubeSwitched(it)) }
  // The counter is read through these by the two displays alone, so a count recomposes nothing else.
  val counter by rememberUpdatedState(
    if (loaded) state.counter.toCounter() else stringResource(Res.string.deck_readout_empty),
  )
  val readout = remember { { counter } }
  val mechanismReadout by rememberUpdatedState(
    state.phase
      ?.step
      ?.readout
      ?.let { stringResource(it) },
  )
  val deckReadout = remember { { mechanismReadout ?: counter } }
  val shownAspect = state.shownAspect
  val runtime = state.duration
  val frame = remember(played, runtime) { { timecodeFrame(played.value, runtime) } }

  PlayerScreen(
    tube =
      Tube(
        transport = transport,
        on = tubeOn,
        loaded = loaded,
        failed = state.failed,
        frameShown = state.frameShown,
        settle = state.settle,
        settleLength = state.settleLength,
        settleStartedAt = state.settleStartedAt,
        noise = pictureNoise(transport, state.searchRate, state.settle),
        slide = state.slide,
        zoom = state.zoomKey,
        // The logo holds at its start until the takeover has gone and the television can be seen.
        ident = state.ident,
        identStartedAt = state.identStartedAt,
      ),
    osd =
      Osd(
        readout = readout,
        tapeSpeed = state.look.tapeSpeed,
        format = state.look.format,
        visible = state.osdShown,
        displayAlways = state.osdAlways,
        speedShown = state.speedShown,
        searchRate = state.searchRate,
        indexing = state.indexTarget,
        tracking = state.look.tracking,
        trackingShown = state.trackingShown,
        stamp =
          state.madeAt
            ?.takeIf { state.dateStamp }
            ?.toTapeDate(zone)
            ?.stamp(),
        frame = frame,
        zoomShown = state.zoomShown,
        zoomOn = state.zoom,
      ),
    panel =
      Panel(
        name = state.name ?: state.madeAt?.toTapeDate(zone)?.date() ?: stringResource(Res.string.player_untitled),
        sleeve = state.sleeve,
        deckReadout = deckReadout,
        deckStatus =
          indexWord(transport, state.indexTarget)?.let { stringResource(it.first, it.second) }
            ?: transport.osd?.let {
              stringResource(Res.string.deck_status, stringResource(it), stringResource(state.look.tapeSpeed.osd))
            },
        transport = transport,
        pending = state.pending,
        loaded = loaded,
        exportFraction = state.export?.fraction,
        mechanism = rememberDeckMechanism(transport, state.phase),
        played = playedFraction,
        runtime = state.duration,
        listTab = state.listTab,
        onDeckBounds = onDeckBounds,
      ),
    look = state.look,
    formats = state.formats,
    remote = state.remote,
    remoteIndex = state.remoteIndex,
    dateStamp = state.dateStamp,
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
    wait = state.wait,
    failed = state.failed,
    failure = state.failure,
    pictureAspect = state.shownAspect,
    shapedAspect = state.shapedAspect,
    televisionLanded = televisionLanded,
    fullscreen = state.fullscreen,
    controlsVisible = state.controlsVisible,
    pictureControls = state.pictureControls,
    list =
      PlayerList(
        visible = state.list.listed,
        entries = state.list.rows,
        pictures = state.list.pictures,
        running = state.duration,
        playing = state.playingPart,
      ),
    picture = { modifier -> TapePicture(model.picture, shownAspect, modifier, PictureScale.Fit) },
    dispatcher = dispatcher,
  )
}

/**
 * Tells [onSwitch] when the tube comes on or goes off after the player opened. A camera's
 * viewfinder has no tube to hear.
 */
@Composable
private fun TubeSwitchEffect(
  on: Boolean,
  onSwitch: (Boolean) -> Unit,
) {
  val heard = !LocalHardwareSet.current.television.viewfinder
  val switched by rememberUpdatedState(onSwitch)
  var was by remember { mutableStateOf(on) }
  LaunchedEffect(on) {
    if (on != was) {
      was = on
      if (heard) switched(on)
    }
  }
}

/**
 * How far a wait has got, for the reel it fills, or null with no wait. The wait is reported
 * in steps, so the reel runs on to each one, and goes straight back when a new wait starts from
 * nothing. Call the result while drawing.
 */
@Composable
private fun rememberWound(fraction: Float?): (() -> Float)? {
  val frozen = LocalMotionFrozen.current
  val wound = remember { Animatable(fraction ?: 0f) }
  LaunchedEffect(fraction, frozen) {
    val target = fraction ?: 0f
    if (frozen || target < wound.value) {
      wound.snapTo(target)
    } else {
      wound.animateTo(target, tween(Motion.Base, easing = LinearEasing))
    }
  }
  val read = remember(wound) { { wound.value } }
  return read.takeIf { fraction != null }
}

/** The takeover that covers the player while a tape goes in or comes out. */
@Immutable
internal data class PlayerTakeover(
  val stage: TakeoverStage,
  /** How far through [stage] the deck is, from 0 to 1. Call it while drawing. */
  val progress: () -> Float,
  /** The sleeve the tape was taken from on the shelf, in root coordinates. */
  val origin: SleeveOrigin?,
  val reducedMotion: Boolean,
  /** The real deck's bounds, in root coordinates. Call it while laying out or drawing. */
  val deckBounds: () -> Rect?,
  /** How far the wait that Seating holds for has got, which fills the supply reel, or null with no wait. */
  val wound: (() -> Float)?,
)

/** The list of what is on the tape, as the sheet over the lower half of the player shows it. */
@Immutable
internal data class PlayerList(
  val visible: Boolean,
  val entries: List<ContentsEntry>,
  val pictures: Map<PartId, ImageBitmap>,
  val running: Duration,
  /** The video that plays now, or null with none. */
  val playing: PartId?,
)

/**
 * The three layouts of design-system.md section 8. The television is upright or on its side with
 * the space it is given, and fullscreen is chosen by the user.
 *
 * [picture] is the live picture. It is a slot so the screen can be shown with no player.
 */
@Composable
internal fun PlayerScreen(
  tube: Tube,
  osd: Osd,
  panel: Panel,
  look: VhsLook,
  formats: List<PackChoice<TapeFormat>>,
  remote: Boolean,
  remoteIndex: RemoteIndex,
  dateStamp: Boolean = true,
  arrival: Arrival,
  takeover: PlayerTakeover?,
  wait: PlayerWait?,
  failed: Boolean,
  failure: MediaError?,
  pictureAspect: Float,
  /** The picture's shape before ZOOM, which the television stands tall or lies wide for. */
  shapedAspect: Float = pictureAspect,
  /** The television has arrived, so it can stand up: it rises lying wide and tips once it is down. */
  televisionLanded: Boolean = true,
  fullscreen: Boolean,
  controlsVisible: Boolean,
  pictureControls: Boolean,
  list: PlayerList,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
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

  run {
    val parts = rememberPlayerParts(tube, osd, panel, arrival, picture, dispatcher)
    PlayerLayouts(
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
      parts = parts,
      controls = controls,
      dispatcher = dispatcher,
      modifier = modifier,
    )
  }

  PictureControlsSheet(
    visible = pictureControls,
    tvGlass = look.tvGlass,
    shape = look.shape,
    format = look.format,
    formats = formats,
    anchor = controls,
    dispatcher = dispatcher,
  )

  ContentsSheet(
    visible = list.visible,
    entries = list.entries,
    pictures = list.pictures,
    running = list.running,
    playing = list.playing,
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

/** The layout the [window] calls for, under the takeover and the wait panel. */
@Composable
private fun PlayerLayouts(
  tube: Tube,
  osd: Osd,
  panel: Panel,
  remote: RemotePanel,
  arrival: Arrival,
  takeover: PlayerTakeover?,
  wait: PlayerWait?,
  pictureAspect: Float,
  shapedAspect: Float,
  televisionLanded: Boolean,
  fullscreen: Boolean,
  controlsVisible: Boolean,
  window: WindowClass,
  parts: PlayerParts,
  controls: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  // The player holds the focus until a control takes it, so the keys of a hardware keyboard reach it.
  // A focused control sees a key first, so Space on a focused button presses that button.
  val focus = remember { FocusRequester() }
  LaunchedEffect(focus) { focus.requestFocus() }
  BoxWithConstraints(
    modifier
      .fillMaxSize()
      .focusRequester(focus)
      .focusTarget()
      .onKeyEvent { event ->
        val action =
          playerShortcut(event.key, tube.loaded, fullscreen, remote.open).takeIf { event.type == KeyEventType.KeyDown }
        if (action != null) dispatcher(action)
        action != null
      },
  ) {
    val layout = playerLayout(fullscreen, window, widerThanTall = maxWidth > maxHeight)
    parts.layout = layout
    // The room is measured by the layout the television is in, so a stance is known a frame after the layout is.
    var room by remember { mutableStateOf(DpSize.Zero) }
    val onRoom = remember { { now: DpSize -> room = now } }
    val stacked = layout == PlayerLayout.Portrait || layout == PlayerLayout.Medium
    val known = !stacked || room != DpSize.Zero
    // The set is in the first stance that is known, and tips over for each change after it.
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(known) { if (known) settled = true }
    val standing =
      Standing(
        stance =
          if (televisionLanded) stanceFor(shapedAspect, layout, room, televisionMeasure()) else TelevisionStance.Wide,
        known = known,
        tips = settled,
      )
    // The picture over a fold has no television, and is cropped as a set lying wide crops it.
    LaunchedEffect(layout, dispatcher) {
      if (layout == PlayerLayout.Tabletop) dispatcher(PlayerAction.Stand(tall = false))
    }
    when (layout) {
      PlayerLayout.Fullscreen -> {
        FullscreenPlayer(tube, osd, panel, pictureAspect, controlsVisible, parts.picture, dispatcher)
      }
      PlayerLayout.Tabletop -> {
        TabletopPlayer(
          tube = tube,
          osd = osd,
          panel = panel,
          remote = remote,
          arrival = arrival,
          pictureAspect = pictureAspect,
          fold = window.fold ?: Rect.Zero,
          parts = parts,
          controls = controls,
          dispatcher = dispatcher,
        )
      }
      PlayerLayout.TwoPane -> {
        LandscapePlayer(panel, remote, arrival, parts, controls, wide = true, dispatcher = dispatcher)
      }
      PlayerLayout.Medium -> {
        MediumPlayer(panel, remote, arrival, standing, onRoom, parts, controls, dispatcher)
      }
      PlayerLayout.Landscape -> {
        LandscapePlayer(panel, remote, arrival, parts, controls, wide = false, dispatcher = dispatcher)
      }
      PlayerLayout.Portrait -> {
        PortraitPlayer(panel, remote, arrival, standing, onRoom, parts, controls, dispatcher)
      }
    }
    if (takeover != null) {
      // The takeover's deck is a copy of the player's, so it is joined where the player's is.
      CompositionLocalProvider(LocalStacked provides (layout == PlayerLayout.Portrait)) {
        TapeTakeover(
          stage = takeover.stage,
          progress = takeover.progress,
          tape = TakeoverTape(panel.name, panel.sleeve.color),
          origin = takeover.origin,
          deckBounds = takeover.deckBounds,
          reducedMotion = takeover.reducedMotion,
          onSkip = dispatcher.rememberRelay(PlayerAction.SkipTakeover),
          wound = takeover.wound,
          deckStatus = panel.deckStatus,
          deckKeys = rememberDeckKeys(panel, dispatcher),
        )
      }
    }
    if (wait != null) WaitPanel(wait, dispatcher, Modifier.align(Alignment.BottomCenter))
  }
}
