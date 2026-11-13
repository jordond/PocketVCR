package app.bekindrewind.feature.deck.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.tape.Sleeve
import app.bekindrewind.feature.deck.ui.PlayerAction
import app.bekindrewind.feature.deck.ui.activeButton
import app.bekindrewind.feature.deck.ui.blursReels
import app.bekindrewind.feature.deck.ui.transportButton
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_exit_fullscreen
import app.bekindrewind.resources.action_picture_controls
import app.bekindrewind.resources.player_export
import app.bekindrewind.ui.components.Deck
import app.bekindrewind.ui.components.DeckKeys
import app.bekindrewind.ui.components.DeckTape
import app.bekindrewind.ui.components.TelevisionArrangement
import app.bekindrewind.ui.components.TransportBar
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.kit.Tag
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/** What the deck and the controls around it show. */
@Immutable
internal data class Panel(
  val name: String,
  val sleeve: Sleeve,
  val readout: String,
  /** The deck's own display, which says what the mechanism is doing in place of the counter. */
  val deckReadout: String,
  /** The line above it: the mode and the tape speed, or null with no tape in. */
  val deckStatus: String?,
  val transport: Transport,
  val pending: DeckButton?,
  val loaded: Boolean,
  val exportFraction: Float?,
  val flap: () -> Float,
  val played: () -> Float,
  val runtime: Duration,
  /** Where the deck is on the screen, for the takeover to start from and end at. */
  val onDeckBounds: (Rect) -> Unit,
)

@Composable
internal fun PortraitPlayer(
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
      PlayerHeader(panel.name, panel.exportFraction, dispatcher)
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
internal fun LandscapePlayer(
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
        PlayerHeader(panel.name, panel.exportFraction, dispatcher)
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
internal fun FullscreenPlayer(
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
        Row(
          modifier = Modifier.align(Alignment.TopEnd),
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DisplayKey(on = tube.displayAlways, onClick = dispatcher.rememberRelay(PlayerAction.Display))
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

/** The deck with its working keys, and under it export beside the picture controls. */
@Composable
private fun DeckAndControls(
  panel: Panel,
  compact: Boolean,
  dispatcher: Dispatcher<PlayerAction>,
) {
  Deck(
    readout = panel.deckReadout,
    modifier = Modifier.fillMaxWidth().onGloballyPositioned { panel.onDeckBounds(it.boundsInRoot()) },
    tape =
      DeckTape(
        label = panel.name,
        sleeveColor = panel.sleeve.color,
        played = panel.played,
        runtime = panel.runtime,
        winding = panel.transport.blursReels,
      ).takeIf { panel.transport != Transport.Empty },
    flap = panel.flap,
    status = panel.deckStatus,
    keys = rememberDeckKeys(panel, dispatcher),
  )
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Button(
      text = Res.string.player_export,
      onClick = dispatcher.rememberRelay(PlayerAction.Export),
      modifier = Modifier.weight(1f),
      size = if (compact) ButtonSize.Medium else ButtonSize.Large,
      enabled = panel.loaded,
      fullWidth = true,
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
