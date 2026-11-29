package com.pocketvcr.feature.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.min
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.kit.overlay.PanelAnchor
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.player.ui.PlayerAction
import com.pocketvcr.feature.player.ui.activeButton
import com.pocketvcr.feature.player.ui.transportButton
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_exit_fullscreen
import com.pocketvcr.resources.action_fullscreen
import com.pocketvcr.resources.action_show_controls
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.LocalStacked
import com.pocketvcr.ui.hardware.deck.TransportBar
import com.pocketvcr.ui.hardware.deck.deckWidthForHeight
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/**
 * [onRoom] is told the room for the television, which its stance is chosen from.
 */
@Composable
internal fun PortraitPlayer(
  panel: DeckPanel,
  remote: RemotePanel,
  arrival: PlayerArrival,
  measured: MeasuredStance,
  onRoom: (DpSize) -> Unit,
  pieces: PlayerPieces,
  controls: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  val transition = updateTransition(remote.open, label = "Remote")
  val joined = LocalHardwareSet.current.joined
  GroundSurface(Ground.Night, modifier = modifier.fillMaxSize()) {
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
          pieces.television(
            Modifier
              .widthIn(max = Theme.sizes.playerTelevisionMax)
              .fillMaxWidth()
              .padding(end = Theme.elevation.lg),
            measured,
          )
        }
      },
      deck = {
        DeckAndRemote(
          panel = panel,
          remote = remote,
          arrival = arrival,
          deck = pieces.deck,
          fit = PlayerRemoteFit.Grows,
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

@Composable
internal fun MediumPlayer(
  panel: DeckPanel,
  remote: RemotePanel,
  arrival: PlayerArrival,
  measured: MeasuredStance,
  onRoom: (DpSize) -> Unit,
  pieces: PlayerPieces,
  controls: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  GroundSurface(Ground.Night, modifier = modifier.fillMaxSize()) {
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
        pieces.television(Modifier, measured)
      }
      DeckAndRemote(
        panel = panel,
        remote = remote,
        arrival = arrival,
        deck = pieces.deck,
        fit = PlayerRemoteFit.Over,
        gap = Theme.spacing.md,
      ) { modifier ->
        ControlRow(panel, ControlRowShape.AtTheEnd, controls, dispatcher, modifier)
      }
    }
  }
}

/**
 * A [wide] one is the two panes of an expanded window, and the other a phone on its side.
 */
@Composable
internal fun LandscapePlayer(
  panel: DeckPanel,
  remote: RemotePanel,
  arrival: PlayerArrival,
  pieces: PlayerPieces,
  controls: PanelAnchor,
  wide: Boolean,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  GroundSurface(Ground.Night, modifier = modifier.fillMaxSize()) {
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
        pieces.television(Modifier, MeasuredStance.Wide)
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
          deck = pieces.deck,
          fit = PlayerRemoteFit.Grows,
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
 * [fold] is the fold's bounds in the window. Nothing is placed on the fold.
 */
@Composable
internal fun TabletopPlayer(
  tube: PlayerTube,
  osd: PlayerOsd,
  panel: DeckPanel,
  remote: RemotePanel,
  arrival: PlayerArrival,
  pictureAspect: Float,
  fold: Rect,
  pieces: PlayerPieces,
  controls: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
  GroundSurface(Ground.Night, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
      GroundSurface(Ground.Screen, modifier = Modifier.fillMaxWidth().height(with(density) { fold.top.toDp() })) {
        Box(Modifier.align(Alignment.Center).aspectRatio(pictureAspect)) {
          TubePicture(tube, pieces.picture)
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
            deck = pieces.deck,
            fit = PlayerRemoteFit.Within,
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
 * Lays the on-screen display over the picture and not over the display, because it belongs to the picture.
 */
@Composable
internal fun FullscreenPlayer(
  tube: PlayerTube,
  osd: PlayerOsd,
  panel: DeckPanel,
  pictureAspect: Float,
  controlsVisible: Boolean,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  val showControls = stringResource(Res.string.action_show_controls)
  GroundSurface(Ground.Screen, modifier = modifier.fillMaxSize()) {
    Box(Modifier.align(Alignment.Center).aspectRatio(pictureAspect)) {
      TubePicture(tube, picture)
      TubeOsd(tube, osd)
    }
    Box(
      Modifier
        .fillMaxSize()
        .pointerInput(dispatcher) { detectTapGestures { dispatcher(PlayerAction.Touch) } }
        .semantics {
          role = Role.Button
          contentDescription = showControls
          onClick(label = showControls) {
            dispatcher(PlayerAction.Touch)
            true
          }
        }.slidesPicture(tube.slide.takeIf { tube.showsPicture }, dispatcher),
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
          FullscreenDisplayKey(on = osd.displayAlways, onClick = dispatcher.rememberRelay(PlayerAction.Display))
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

@Composable
private fun FloatingTransport(
  panel: DeckPanel,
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
