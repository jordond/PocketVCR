package com.pocketvcr.feature.deck.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.feature.deck.ui.PlayerAction
import com.pocketvcr.feature.deck.ui.activeButton
import com.pocketvcr.feature.deck.ui.transportButton
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_exit_fullscreen
import com.pocketvcr.resources.action_picture_controls
import com.pocketvcr.resources.action_remote
import com.pocketvcr.resources.player_export
import com.pocketvcr.ui.components.Deck
import com.pocketvcr.ui.components.DeckKeys
import com.pocketvcr.ui.components.DeckTape
import com.pocketvcr.ui.components.Remote
import com.pocketvcr.ui.components.RemoteControls
import com.pocketvcr.ui.components.TransportBar
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** What the deck and the controls around it show. */
@Immutable
internal data class Panel(
  val name: String,
  val sleeve: Sleeve,
  /** The deck's own display, which says what the mechanism is doing in place of the counter. */
  val deckReadout: String,
  /** The line above it: the mode and the tape speed, or null with no tape in. */
  val deckStatus: String?,
  val transport: Transport,
  val pending: DeckButton?,
  val loaded: Boolean,
  val exportFraction: Float?,
  val mechanism: DeckMechanism,
  val played: () -> Float,
  val runtime: Duration,
  /** Where the deck is on the screen, for the takeover to start from and end at. */
  val onDeckBounds: (Rect) -> Unit,
)

/** The remote, and whether it is out over the deck. */
@Immutable
internal data class RemotePanel(
  val controls: RemoteControls,
  val open: Boolean,
)

/** The television over the deck, with export and the two control buttons under them. A short screen scrolls. */
@Composable
internal fun PortraitPlayer(
  tube: Tube,
  osd: Osd,
  panel: Panel,
  remote: RemotePanel,
  arrival: Arrival,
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
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      PlayerHeader(
        name = panel.name,
        exportFraction = panel.exportFraction,
        remoteOpen = remote.open,
        compact = false,
        dispatcher = dispatcher,
        modifier = Modifier.graphicsLayer { alpha = arrival.chromeAlpha() },
      )
      PlayerTelevision(
        tube = tube,
        osd = osd,
        arrival = arrival,
        picture = picture,
        dispatcher = dispatcher,
        modifier =
          Modifier
            .widthIn(max = Theme.sizes.playerTelevisionMax)
            .fillMaxWidth()
            .padding(end = Theme.elevation.lg),
      )
      DeckAndRemote(
        panel = panel,
        remote = remote,
        arrival = arrival,
        compact = false,
        dispatcher = dispatcher,
        modifier = Modifier.widthIn(max = Theme.sizes.playerTelevisionMax),
      )
    }
  }
}

/**
 * The television at the left, as large as the height allows, and the name, the deck and the
 * buttons in a column at the right, which scrolls where the screen is too short for it.
 */
@Composable
internal fun LandscapePlayer(
  tube: Tube,
  osd: Osd,
  panel: Panel,
  remote: RemotePanel,
  arrival: Arrival,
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
        modifier = Modifier.weight(1f).fillMaxHeight().padding(end = Theme.elevation.lg),
        contentAlignment = Alignment.Center,
      ) {
        PlayerTelevision(
          tube = tube,
          osd = osd,
          arrival = arrival,
          picture = picture,
          dispatcher = dispatcher,
        )
      }
      Column(
        modifier =
          Modifier
            .width(Theme.sizes.playerSidePanel)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs, Alignment.CenterVertically),
      ) {
        PlayerHeader(
          name = panel.name,
          exportFraction = panel.exportFraction,
          remoteOpen = remote.open,
          compact = true,
          dispatcher = dispatcher,
          modifier = Modifier.graphicsLayer { alpha = arrival.chromeAlpha() },
        )
        DeckAndRemote(panel, remote, arrival, compact = true, dispatcher = dispatcher)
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

/**
 * The deck with its working keys over the row of export, the remote button and the picture
 * controls button. The remote slides up over all of it, and the deck gives way: it fades out and
 * can be neither pressed nor focused while the remote is out.
 */
@Composable
private fun DeckAndRemote(
  panel: Panel,
  remote: RemotePanel,
  arrival: Arrival,
  compact: Boolean,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  val still = LocalReducedMotion.current
  // One transition, so the deck gives way in step with the remote.
  val transition = updateTransition(remote.open, label = "Remote")
  val deckAlpha by transition.animateFloat(
    transitionSpec = { tween(Motion.Slow, easing = Motion.EaseOut) },
    label = "DeckGivesWay",
  ) { open -> if (open) 0f else 1f }
  Box(modifier, contentAlignment = Alignment.TopCenter) {
    Column(
      modifier =
        Modifier
          .graphicsLayer { alpha = deckAlpha }
          .focusProperties { canFocus = !remote.open }
          .then(if (remote.open) Modifier.clearAndSetSemantics {}.swallowPointerInput() else Modifier),
      verticalArrangement = Arrangement.spacedBy(if (compact) Theme.spacing.xs else Theme.spacing.sm),
    ) {
      Deck(
        readout = panel.deckReadout,
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(end = Theme.elevation.md)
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
        elevation = Theme.elevation.md,
        status = panel.deckStatus,
        keys = rememberDeckKeys(panel, dispatcher),
      )
      ControlRow(panel, compact, dispatcher, Modifier.graphicsLayer { alpha = arrival.chromeAlpha() })
    }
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
        modifier = Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures { } },
      )
    }
  }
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

/** Export, and beside it the button that brings out the remote and the picture controls button. */
@Composable
private fun ControlRow(
  panel: Panel,
  compact: Boolean,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Button(
      text = Res.string.player_export,
      onClick = dispatcher.rememberRelay(PlayerAction.Export),
      modifier = Modifier.weight(1f),
      size = if (compact) ButtonSize.Small else ButtonSize.Medium,
      enabled = panel.loaded,
      fullWidth = true,
    )
    IconButton(
      icon = Icons.Remote,
      contentDescription = stringResource(Res.string.action_remote),
      onClick = dispatcher.rememberRelay(PlayerAction.Remote(true)),
      enabled = panel.loaded,
    )
    IconButton(
      icon = Icons.PictureControls,
      contentDescription = stringResource(Res.string.action_picture_controls),
      onClick = dispatcher.rememberRelay(PlayerAction.PictureControls(true)),
      enabled = panel.loaded,
    )
  }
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
  )
}

private class PreviewPlayer(
  val tube: Tube,
  val osd: Osd,
  val panel: Panel,
)

private fun previewPlayer(
  transport: Transport,
  status: String?,
  searchRate: Float? = null,
  pending: DeckButton? = null,
  exportFraction: Float? = null,
): PreviewPlayer {
  val loaded = transport != Transport.Empty && transport != Transport.Loading
  val readout = if (loaded) "0:12:34" else "-:--:--"
  return PreviewPlayer(
    tube =
      Tube(
        transport = transport,
        on = transport != Transport.Empty,
        loaded = loaded,
        failed = false,
        frameShown = true,
        settle = null,
        settleLength = Duration.ZERO,
        settleStartedAt = null,
        noise = pictureNoise(transport, searchRate, settle = null),
      ),
    osd =
      Osd(
        readout = readout,
        tapeSpeed = TapeSpeed.SP,
        format = TapeFormat.Vhs,
        visible = true,
        displayAlways = false,
        speedShown = false,
        searchRate = searchRate,
        tracking = 0f,
        trackingShown = false,
      ),
    panel =
      Panel(
        name = "Summer at the lake, 1994",
        sleeve = Sleeve.Teal,
        deckReadout = readout,
        deckStatus = status,
        transport = transport,
        pending = pending,
        loaded = loaded,
        exportFraction = exportFraction,
        mechanism = restingDeckMechanism(loaded),
        played = { 0.35f },
        runtime = 42.minutes,
        onDeckBounds = {},
      ),
  )
}

private class PlayerProvider : PreviewParameterProvider<PreviewPlayer> {
  override val values =
    sequenceOf(
      previewPlayer(Transport.Playing, status = "PLAY  SP"),
      previewPlayer(Transport.Paused, status = "PAUSE  SP", exportFraction = 0.4f),
      previewPlayer(Transport.Cue, status = "CUE  SP", searchRate = 5f),
      previewPlayer(Transport.Rewind, status = "REW  SP"),
      previewPlayer(Transport.Stopped, status = "STOP  SP", pending = DeckButton.Play),
      previewPlayer(Transport.Empty, status = null),
    )
}

@Composable
private fun previewRemote(player: PreviewPlayer): RemotePanel =
  RemotePanel(
    controls = rememberRemoteControls(VhsLook(), enabled = player.tube.loaded, dispatcher = {}),
    open = false,
  )

@Composable
private fun PreviewLayoutPicture(modifier: Modifier) {
  Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF2E6F95), Color(0xFFE0A458), Color(0xFF8C2F39)))))
}

@Preview
@Composable
private fun PortraitPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  Theme {
    PortraitPlayer(
      tube = player.tube,
      osd = player.osd,
      panel = player.panel,
      remote = previewRemote(player),
      arrival = Arrival.Settled,
      picture = { PreviewLayoutPicture(it) },
      dispatcher = {},
    )
  }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun LandscapePlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  Theme {
    LandscapePlayer(
      tube = player.tube,
      osd = player.osd,
      panel = player.panel,
      remote = previewRemote(player),
      arrival = Arrival.Settled,
      picture = { PreviewLayoutPicture(it) },
      dispatcher = {},
    )
  }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun FullscreenPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  Theme {
    FullscreenPlayer(
      tube = player.tube,
      osd = player.osd,
      panel = player.panel,
      pictureAspect = 4f / 3f,
      controlsVisible = true,
      picture = { PreviewLayoutPicture(it) },
      dispatcher = {},
    )
  }
}
