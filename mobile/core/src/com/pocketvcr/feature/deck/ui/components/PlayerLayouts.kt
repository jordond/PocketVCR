package com.pocketvcr.feature.deck.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.min
import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.feature.deck.ui.PlayerAction
import com.pocketvcr.feature.deck.ui.PlayerListTab
import com.pocketvcr.feature.deck.ui.activeButton
import com.pocketvcr.feature.deck.ui.transportButton
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_exit_fullscreen
import com.pocketvcr.resources.action_fullscreen
import com.pocketvcr.resources.action_picture_controls
import com.pocketvcr.resources.action_remote
import com.pocketvcr.resources.player_export
import com.pocketvcr.resources.player_list_description
import com.pocketvcr.resources.player_list_tab
import com.pocketvcr.ui.components.Deck
import com.pocketvcr.ui.components.DeckKeys
import com.pocketvcr.ui.components.DeckList
import com.pocketvcr.ui.components.DeckTape
import com.pocketvcr.ui.components.LocalHardwareSet
import com.pocketvcr.ui.components.LocalStacked
import com.pocketvcr.ui.components.Remote
import com.pocketvcr.ui.components.RemoteControls
import com.pocketvcr.ui.components.TelevisionStance
import com.pocketvcr.ui.components.TransportBar
import com.pocketvcr.ui.components.deckWidthForHeight
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.PanelAnchor
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.panelAnchor
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/** What the deck and the controls around it show. */
@Immutable
internal data class Panel(
  val name: String,
  val sleeve: Sleeve,
  /** The deck's own display, which says what the mechanism is doing in place of the counter. Read by the display alone. */
  val deckReadout: () -> String,
  /** The line above it: the mode and the tape speed, or null with no tape in. */
  val deckStatus: String?,
  val transport: Transport,
  val pending: DeckButton?,
  val loaded: Boolean,
  val exportFraction: Float?,
  val mechanism: DeckMechanism,
  val played: () -> Float,
  val runtime: Duration,
  /** Which video plays, out of the tape's, or null on a tape of one, which has no list to open. */
  val listTab: PlayerListTab? = null,
  /** Where the deck is on the screen, for the takeover to start from and end at. */
  val onDeckBounds: (Rect) -> Unit,
)

/** The remote, and whether it is out over the deck. */
@Immutable
internal data class RemotePanel(
  val controls: RemoteControls,
  val open: Boolean,
)

/**
 * The parts of the player that are the same object in every layout. Each is one node that moves
 * between the layouts, so a window that changes class, turns or folds neither rebuilds the platform
 * surface under the [picture] nor restarts the deck, and the [television] and the [deck] travel to
 * their new places and do not jump there.
 */
@Stable
internal class PlayerParts(
  val picture: @Composable (Modifier) -> Unit,
  val television: @Composable (Modifier, Standing) -> Unit,
  val deck: @Composable (Modifier) -> Unit,
) {
  /** The layout the parts are in, which the screen names before it places them. It is not state: only a placement reads it. */
  var layout: Any? = null
}

/** With reduced motion the television and the deck do not travel. */
@Composable
internal fun rememberPlayerParts(
  tube: Tube,
  osd: Osd,
  panel: Panel,
  arrival: Arrival,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
): PlayerParts {
  val currentTube by rememberUpdatedState(tube)
  val currentOsd by rememberUpdatedState(osd)
  val currentPanel by rememberUpdatedState(panel)
  val currentArrival by rememberUpdatedState(arrival)
  val currentPicture by rememberUpdatedState(picture)
  val currentDispatcher by rememberUpdatedState(dispatcher)
  val still by rememberUpdatedState(LocalReducedMotion.current)
  val scope = rememberCoroutineScope()
  return remember(scope) {
    val movingPicture = movableContentOf<Modifier> { currentPicture(it) }
    lateinit var parts: PlayerParts
    val televisionTravel = PartTravel({ parts.layout }, { still }, scope)
    val deckTravel = PartTravel({ parts.layout }, { still }, scope)
    parts =
      PlayerParts(
        picture = movingPicture,
        television =
          movableContentOf { modifier, standing ->
            PlayerTelevision(
              tube = currentTube,
              osd = currentOsd,
              standing = standing,
              arrival = currentArrival,
              picture = movingPicture,
              dispatcher = currentDispatcher,
              modifier = modifier.travels(televisionTravel),
            )
          },
        deck =
          movableContentOf { modifier ->
            PlayerDeck(currentPanel, currentDispatcher, modifier.travels(deckTravel))
          },
      )
    parts
  }
}

/** The deck with its working keys, which tells the takeover where it is. */
@Composable
private fun PlayerDeck(
  panel: Panel,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  // Joined to the television over it, the deck is as wide as it and throws the same shadow.
  val joined = LocalHardwareSet.current.joined && LocalStacked.current
  val elevation = if (joined) Theme.elevation.lg else Theme.elevation.md
  Deck(
    readout = panel.deckReadout,
    modifier =
      modifier
        .padding(end = elevation)
        .onGloballyPositioned { panel.onDeckBounds(it.boundsInRoot()) },
    tape =
      DeckTape(
        label = panel.name,
        sleeveColor = panel.sleeve.color,
        played = panel.played,
        runtime = panel.runtime,
        reels = panel.mechanism.reels,
      ).takeIf { panel.transport != Transport.Empty },
    lid = panel.mechanism.lid,
    elevation = elevation,
    status = panel.deckStatus,
    keys = rememberDeckKeys(panel, dispatcher),
    list = rememberDeckList(panel.listTab, dispatcher),
    clockUnset = panel.transport == Transport.Empty,
  )
}

/**
 * The television over the deck, with export and the two control buttons under them, spread
 * over the window's height ([PortraitStack]). A short screen scrolls. [onRoom] is told the room
 * there is for the television, which its stance is chosen from ([standing]).
 */
@Composable
internal fun PortraitPlayer(
  panel: Panel,
  remote: RemotePanel,
  arrival: Arrival,
  standing: Standing,
  onRoom: (DpSize) -> Unit,
  parts: PlayerParts,
  controls: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
) {
  val transition = updateTransition(remote.open, label = "Remote")
  val joined = LocalHardwareSet.current.joined
  Ground(Ground.Night, modifier = Modifier.fillMaxSize()) {
    PortraitStack(
      joined = joined,
      onRoom = onRoom,
      // Out from the first frame it starts to come up to the last frame it goes down in.
      remoteOut = transition.currentState || transition.targetState,
      header = {
        PlayerHeader(
          name = panel.name,
          exportFraction = panel.exportFraction,
          remoteOpen = remote.open,
          compact = false,
          dispatcher = dispatcher,
          modifier = Modifier.graphicsLayer { alpha = arrival.chromeAlpha() },
        )
      },
      television = {
        CompositionLocalProvider(LocalStacked provides true) {
          parts.television(
            Modifier
              .widthIn(max = Theme.sizes.playerTelevisionMax)
              .fillMaxWidth()
              .padding(end = Theme.elevation.lg),
            standing,
          )
        }
      },
      deck = {
        DeckAndRemote(
          panel = panel,
          remote = remote,
          arrival = arrival,
          deck = parts.deck,
          fit = RemoteFit.Grows,
          modifier = Modifier.widthIn(max = Theme.sizes.playerTelevisionMax),
          stacked = true,
          transition = transition,
        ) { modifier ->
          ControlRow(panel, ControlRowShape.Filled, controls, dispatcher, modifier)
        }
      },
    )
  }
}

/**
 * The player of a window of medium width that is taller than it is wide: the television
 * as large as the room over the deck allows, the deck in its wide arrangement across the window,
 * and the control buttons at the end edge. Nothing scrolls, and the remote comes out over the deck
 * at its own width. [onRoom] is told that room, which the television's stance is chosen from ([standing]).
 */
@Composable
internal fun MediumPlayer(
  panel: Panel,
  remote: RemotePanel,
  arrival: Arrival,
  standing: Standing,
  onRoom: (DpSize) -> Unit,
  parts: PlayerParts,
  controls: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
) {
  val density = LocalDensity.current
  Ground(Ground.Night, modifier = Modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .safeDrawingPadding()
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.xl),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      PlayerHeader(
        name = panel.name,
        exportFraction = panel.exportFraction,
        remoteOpen = remote.open,
        compact = false,
        dispatcher = dispatcher,
        modifier = Modifier.graphicsLayer { alpha = arrival.chromeAlpha() },
      )
      Box(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(end = Theme.elevation.lg)
            .onSizeChanged { onRoom(with(density) { DpSize(it.width.toDp(), it.height.toDp()) }) },
        contentAlignment = Alignment.Center,
      ) {
        parts.television(Modifier, standing)
      }
      DeckAndRemote(
        panel = panel,
        remote = remote,
        arrival = arrival,
        deck = parts.deck,
        fit = RemoteFit.Over,
        gap = Theme.spacing.md,
      ) { modifier ->
        ControlRow(panel, ControlRowShape.AtTheEnd, controls, dispatcher, modifier)
      }
    }
  }
}

/**
 * The television at the left, as large as the height allows, and the name, the deck and the
 * buttons in a column at the right, which scrolls where the screen is too short for it. A [wide]
 * one is the two panes of an expanded window, and the other a phone on its side.
 */
@Composable
internal fun LandscapePlayer(
  panel: Panel,
  remote: RemotePanel,
  arrival: Arrival,
  parts: PlayerParts,
  controls: PanelAnchor,
  wide: Boolean,
  dispatcher: Dispatcher<PlayerAction>,
) {
  Ground(Ground.Night, modifier = Modifier.fillMaxSize()) {
    Row(
      modifier =
        Modifier
          .fillMaxSize()
          .safePadding(WindowInsetsSides.Horizontal)
          .padding(horizontal = Theme.spacing.screenSide),
      horizontalArrangement = Arrangement.spacedBy(if (wide) Theme.sizes.paneSpacer else Theme.spacing.lg),
    ) {
      Box(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxHeight()
            .safePadding(WindowInsetsSides.Vertical)
            .padding(
              end = Theme.elevation.lg,
              top = if (wide) Theme.spacing.xl else Theme.spacing.sm,
              bottom = if (wide) Theme.spacing.xl else Theme.spacing.sm,
            ),
        contentAlignment = Alignment.Center,
      ) {
        parts.television(Modifier, Standing.Wide)
      }
      Column(
        modifier =
          Modifier
            .width(if (wide) Theme.sizes.paneWidth else Theme.sizes.playerSidePanel)
            .fillMaxHeight()
            .scrollUnderBars(rememberScrollState())
            .padding(vertical = if (wide) Theme.spacing.xl else Theme.spacing.sm),
        verticalArrangement =
          Arrangement.spacedBy(if (wide) Theme.spacing.xl else Theme.spacing.xs, Alignment.CenterVertically),
      ) {
        PlayerHeader(
          name = panel.name,
          exportFraction = panel.exportFraction,
          remoteOpen = remote.open,
          compact = !wide,
          dispatcher = dispatcher,
          modifier = Modifier.graphicsLayer { alpha = arrival.chromeAlpha() },
        )
        DeckAndRemote(
          panel = panel,
          remote = remote,
          arrival = arrival,
          deck = parts.deck,
          fit = RemoteFit.Grows,
          gap = if (wide) Theme.spacing.md else Theme.spacing.xs,
        ) { modifier ->
          ControlRow(
            panel = panel,
            shape = if (wide) ControlRowShape.Filled else ControlRowShape.Small,
            controls = controls,
            dispatcher = dispatcher,
            modifier = modifier,
          )
        }
      }
    }
  }
}

/**
 * The player of a foldable that is half open with its fold lying across. [fold] is the
 * fold's bounds in the window. The picture is alone in the half above it, at its own shape on
 * black, as in fullscreen. The deck and every control are in the half below it, and nothing is on
 * the fold.
 */
@Composable
internal fun TabletopPlayer(
  tube: Tube,
  osd: Osd,
  panel: Panel,
  remote: RemotePanel,
  arrival: Arrival,
  pictureAspect: Float,
  fold: Rect,
  parts: PlayerParts,
  controls: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
) {
  val density = LocalDensity.current
  val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
  Ground(Ground.Night, modifier = Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
      Ground(Ground.Screen, modifier = Modifier.fillMaxWidth().height(with(density) { fold.top.toDp() })) {
        Box(Modifier.align(Alignment.Center).aspectRatio(pictureAspect)) {
          TubePicture(tube, parts.picture)
          TubeOsd(tube, osd)
        }
        Box(
          Modifier
            .fillMaxSize()
            .windowInsetsPadding(sides.union(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)))
            .padding(Theme.spacing.md)
            .graphicsLayer { alpha = arrival.chromeAlpha() },
        ) {
          Tag(panel.name, modifier = Modifier.align(Alignment.TopStart))
          if (tube.loaded) {
            IconButton(
              icon = Icons.Fullscreen,
              contentDescription = stringResource(Res.string.action_fullscreen),
              onClick = dispatcher.rememberRelay(PlayerAction.Fullscreen(true)),
              modifier = Modifier.align(Alignment.TopEnd),
            )
          }
        }
      }
      Spacer(Modifier.height(with(density) { fold.height.toDp() }))
      Row(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .windowInsetsPadding(sides.union(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)))
            .padding(Theme.spacing.xl),
        horizontalArrangement = Arrangement.spacedBy(Theme.sizes.paneSpacer),
      ) {
        BoxWithConstraints(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
          val fits = deckWidthForHeight(maxHeight, keyed = true) + Theme.elevation.md
          DeckAndRemote(
            panel = panel,
            remote = remote,
            arrival = arrival,
            deck = parts.deck,
            fit = RemoteFit.Within,
            modifier = Modifier.width(min(Theme.sizes.deckTabletop, fits)),
          )
        }
        Column(
          modifier = Modifier.weight(1f).fillMaxHeight().graphicsLayer { alpha = arrival.chromeAlpha() },
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          PlayerHeader(
            name = panel.name,
            exportFraction = panel.exportFraction,
            remoteOpen = remote.open,
            compact = false,
            dispatcher = dispatcher,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RemoteButton(panel, dispatcher)
            PictureControlsButton(panel, controls, dispatcher)
          }
          ExportButton(panel, ButtonSize.Medium, dispatcher, Modifier.padding(end = Theme.elevation.sm))
        }
      }
    }
  }
}

/**
 * The picture at its own shape, as large as the display allows. The on-screen display is laid
 * over the picture and not over the display, because it belongs to the picture.
 */
@Composable
internal fun FullscreenPlayer(
  tube: Tube,
  osd: Osd,
  panel: Panel,
  pictureAspect: Float,
  controlsVisible: Boolean,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
) {
  Ground(Ground.Screen, modifier = Modifier.fillMaxSize()) {
    Box(Modifier.align(Alignment.Center).aspectRatio(pictureAspect)) {
      TubePicture(tube, picture)
      TubeOsd(tube, osd)
    }
    Box(
      Modifier
        .fillMaxSize()
        .pointerInput(dispatcher) { detectTapGestures { dispatcher(PlayerAction.Touch) } }
        .slidesPicture(tube.slide.takeIf { tube.showsPicture }, dispatcher),
    )
    AnimatedVisibility(
      visible = controlsVisible,
      modifier = Modifier.fillMaxSize(),
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      Box(Modifier.fillMaxSize().safeDrawingPadding().padding(Theme.spacing.md)) {
        Tag(panel.name, modifier = Modifier.align(Alignment.TopStart))
        Row(
          modifier = Modifier.align(Alignment.TopEnd),
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DisplayKey(on = osd.displayAlways, onClick = dispatcher.rememberRelay(PlayerAction.Display))
          IconButton(
            icon = Icons.ExitFullscreen,
            contentDescription = stringResource(Res.string.action_exit_fullscreen),
            onClick = dispatcher.rememberRelay(PlayerAction.Fullscreen(false)),
          )
        }
        FloatingTransport(panel, dispatcher, Modifier.align(Alignment.BottomCenter))
      }
    }
  }
}

/** How the remote fits where the deck is when it is out. */
private enum class RemoteFit {
  /** As wide as the deck, and the space the deck had grows to its height. The column it is in scrolls. */
  Grows,

  /** At its own width over the deck, from the deck's bottom up over whatever is above it. Nothing moves. */
  Over,

  /** At its own width in the space the deck has, scrolling there. Nothing of it leaves that space. */
  Within,
}

/**
 * The deck over [controls], the row of buttons under it where the layout has one there. The
 * remote slides up over all of it, and the deck gives way: it fades out and can be neither pressed
 * nor focused while the remote is out.
 */
@Composable
private fun DeckAndRemote(
  panel: Panel,
  remote: RemotePanel,
  arrival: Arrival,
  deck: @Composable (Modifier) -> Unit,
  fit: RemoteFit,
  modifier: Modifier = Modifier,
  gap: Dp = Theme.spacing.sm,
  /** The television stands straight on this deck ([LocalStacked]). */
  stacked: Boolean = false,
  // One transition, so the deck gives way in step with the remote.
  transition: Transition<Boolean> = updateTransition(remote.open, label = "Remote"),
  controls: (@Composable (Modifier) -> Unit)? = null,
) {
  val still = LocalReducedMotion.current
  val deckAlpha by transition.animateFloat(
    transitionSpec = { tween(Motion.Slow, easing = Motion.EaseOut) },
    label = "DeckGivesWay",
  ) { open -> if (open) 0f else 1f }
  val remoteOut: @Composable (Modifier) -> Unit = { remoteModifier ->
    transition.AnimatedVisibility(
      visible = { open -> open },
      enter =
        if (still) {
          fadeIn()
        } else {
          slideInVertically(tween(Motion.Slow, easing = Motion.EaseOut)) { it } + fadeIn()
        },
      exit =
        if (still) {
          fadeOut()
        } else {
          slideOutVertically(tween(Motion.Slow, easing = Motion.EaseIn)) { it } + fadeOut()
        },
    ) {
      Remote(
        controls = remote.controls,
        // The deck under the remote is not to be pressed through the gaps between its keys.
        modifier =
          remoteModifier
            .pointerInput(Unit) { detectTapGestures { } }
            // Only where the remote grows the column it is in is there anything to scroll.
            .then(if (fit == RemoteFit.Grows) Modifier.scrolledIntoView(settled = !transition.isRunning) else Modifier),
      )
    }
  }
  Box(modifier, contentAlignment = Alignment.TopCenter) {
    Column(
      modifier =
        Modifier
          .graphicsLayer { alpha = deckAlpha }
          .focusProperties { canFocus = !remote.open }
          .then(if (remote.open) Modifier.clearAndSetSemantics {}.swallowPointerInput() else Modifier),
      verticalArrangement = Arrangement.spacedBy(gap),
    ) {
      CompositionLocalProvider(LocalStacked provides stacked) { deck(Modifier.fillMaxWidth()) }
      controls?.invoke(Modifier.graphicsLayer { alpha = arrival.chromeAlpha() })
    }
    val ownWidth = Modifier.width(Theme.sizes.remoteWidth)
    when (fit) {
      RemoteFit.Grows -> {
        remoteOut(Modifier.fillMaxWidth())
      }
      RemoteFit.Over -> {
        Box(
          modifier = Modifier.matchParentSize().wrapContentHeight(Alignment.Bottom, unbounded = true),
          contentAlignment = Alignment.BottomCenter,
        ) {
          remoteOut(ownWidth)
        }
      }
      RemoteFit.Within -> {
        Box(
          modifier = Modifier.matchParentSize().verticalScroll(rememberScrollState()),
          contentAlignment = Alignment.TopCenter,
        ) {
          remoteOut(ownWidth)
        }
      }
    }
  }
}

/**
 * The remote is taller than the deck it covers, so on a short phone its foot row would open under
 * the screen's bottom edge and the home indicator. Once it has come up, the screen scrolls until
 * the whole remote and the inset under it are in view.
 */
@Composable
private fun Modifier.scrolledIntoView(settled: Boolean): Modifier {
  val requester = remember { BringIntoViewRequester() }
  val density = LocalDensity.current
  val under = WindowInsets.safeDrawing.getBottom(density) + with(density) { Theme.spacing.md.roundToPx() }
  var size by remember { mutableStateOf(IntSize.Zero) }
  LaunchedEffect(settled, size, under) {
    if (settled && size != IntSize.Zero) {
      requester.bringIntoView(Rect(0f, 0f, size.width.toFloat(), (size.height + under).toFloat()))
    }
  }
  return onSizeChanged { size = it }.bringIntoViewRequester(requester)
}

/** Takes every press before what is inside can, for content that is on screen but out of use. */
private fun Modifier.swallowPointerInput(): Modifier =
  pointerInput(Unit) {
    awaitPointerEventScope {
      while (true) {
        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
      }
    }
  }

private enum class ControlRowShape {
  /** Export fills the row, before the two buttons. */
  Filled,

  /** The same with a small export, for the column beside the television on a phone on its side. */
  Small,

  /** The two buttons and then export at the widest a button is, all at the end edge. */
  AtTheEnd,
}

/** Export, the button that brings out the remote, and the picture controls button. */
@Composable
private fun ControlRow(
  panel: Panel,
  shape: ControlRowShape,
  controls: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  if (shape == ControlRowShape.AtTheEnd) {
    Row(
      modifier = modifier.fillMaxWidth().padding(end = Theme.elevation.sm),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm, Alignment.End),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      RemoteButton(panel, dispatcher)
      PictureControlsButton(panel, controls, dispatcher)
      ExportButton(panel, ButtonSize.Medium, dispatcher, Modifier.width(Theme.sizes.buttonMaxWidth))
    }
  } else {
    Row(
      modifier = modifier,
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ExportButton(
        panel = panel,
        size = if (shape == ControlRowShape.Small) ButtonSize.Small else ButtonSize.Medium,
        dispatcher = dispatcher,
        modifier = Modifier.weight(1f),
      )
      RemoteButton(panel, dispatcher)
      PictureControlsButton(panel, controls, dispatcher)
    }
  }
}

@Composable
private fun ExportButton(
  panel: Panel,
  size: ButtonSize,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  Button(
    text = Res.string.player_export,
    onClick = dispatcher.rememberRelay(PlayerAction.Export),
    modifier = modifier,
    size = size,
    enabled = panel.loaded,
    fullWidth = true,
  )
}

@Composable
private fun RemoteButton(
  panel: Panel,
  dispatcher: Dispatcher<PlayerAction>,
) {
  IconButton(
    icon = Icons.Remote,
    contentDescription = stringResource(Res.string.action_remote),
    onClick = dispatcher.rememberRelay(PlayerAction.Remote(true)),
    enabled = panel.loaded,
  )
}

/** The picture controls open from this button, so it is their [anchor] on a large window. */
@Composable
private fun PictureControlsButton(
  panel: Panel,
  anchor: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
) {
  IconButton(
    icon = Icons.PictureControls,
    contentDescription = stringResource(Res.string.action_picture_controls),
    onClick = dispatcher.rememberRelay(PlayerAction.PictureControls(true)),
    modifier = Modifier.panelAnchor(anchor),
    enabled = panel.loaded,
  )
}

@Composable
internal fun rememberDeckKeys(
  panel: Panel,
  dispatcher: Dispatcher<PlayerAction>,
): DeckKeys =
  remember(panel.transport, panel.pending, dispatcher) {
    DeckKeys(
      onCommand = { button -> dispatcher(PlayerAction.Press(button)) },
      onEject = { dispatcher(PlayerAction.Eject) },
      active = panel.transport.activeButton,
      pending = panel.pending?.transportButton,
      playing = panel.transport == Transport.Playing,
      enabled = panel.transport != Transport.Empty,
      onHold = { button, held -> dispatcher(PlayerAction.Hold(button, held)) },
    )
  }

@Composable
private fun rememberDeckList(
  tab: PlayerListTab?,
  dispatcher: Dispatcher<PlayerAction>,
): DeckList? {
  if (tab == null) return null
  val label = stringResource(Res.string.player_list_tab, tab.number, tab.of)
  val description = stringResource(Res.string.player_list_description, tab.number, tab.of)
  return remember(tab, label, description, dispatcher) {
    DeckList(label, description, onOpen = { dispatcher(PlayerAction.OpenList(true)) })
  }
}

/** The print pill of fullscreen, where the deck and its keys are not on screen. */
@Composable
private fun FloatingTransport(
  panel: Panel,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  TransportBar(
    onCommand = { button -> dispatcher(PlayerAction.Press(button)) },
    modifier = modifier,
    active = panel.transport.activeButton,
    pending = panel.pending?.transportButton,
    playing = panel.transport == Transport.Playing,
    enabled = panel.transport != Transport.Empty,
    onHold = { button, held -> dispatcher(PlayerAction.Hold(button, held)) },
    trailing =
      panel.listTab?.let { tab -> { ListKey(tab, onClick = { dispatcher(PlayerAction.OpenList(true)) }) } },
  )
}
