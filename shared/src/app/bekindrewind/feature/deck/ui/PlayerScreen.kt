package app.bekindrewind.feature.deck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.platform.media.PictureScale
import app.bekindrewind.core.platform.media.TapePicture
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_eject
import app.bekindrewind.resources.action_rename
import app.bekindrewind.resources.deck_readout_empty
import app.bekindrewind.resources.osd_no_signal
import app.bekindrewind.resources.player_error_retry
import app.bekindrewind.resources.player_error_title
import app.bekindrewind.resources.player_export
import app.bekindrewind.resources.player_now_playing
import app.bekindrewind.resources.player_rewind_reminder
import app.bekindrewind.resources.player_untitled
import app.bekindrewind.ui.components.BlueScreen
import app.bekindrewind.ui.components.Deck
import app.bekindrewind.ui.components.DeckTape
import app.bekindrewind.ui.components.OsdOverlay
import app.bekindrewind.ui.components.Television
import app.bekindrewind.ui.components.TransportBar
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
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.SleeveColor
import app.bekindrewind.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

@Composable
internal fun PlayerScreen(
  model: PlayerModel,
  onEjected: () -> Unit,
) {
  val state by model.collectAsState()

  HandleEvents(model) { event ->
    when (event) {
      PlayerModel.Event.Ejected -> onEjected()
    }
  }
  LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.background() }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    onBackCompleted = model::eject,
  )

  val dispatcher =
    rememberDispatcher<PlayerAction> { action ->
      when (action) {
        is PlayerAction.Press -> model.press(action.button)
        is PlayerAction.Hold -> model.hold(action.button, action.held)
        PlayerAction.Eject -> model.eject()
        PlayerAction.Retry -> model.retry()
      }
    }

  PlayerScreen(
    transport = state.transport,
    counter = state.counter,
    tapeSpeed = state.tapeSpeed,
    osdVisible = state.osdVisible,
    pending = state.pending,
    failed = state.failed,
    rewindReminder = state.rewindReminder,
    tapeName = null,
    picture = { modifier -> TapePicture(model.picture, modifier, PictureScale.Fit) },
    dispatcher = dispatcher,
  )
}

/** [picture] is the live picture. It is a slot so the screen can be shown with no player. */
@Composable
internal fun PlayerScreen(
  transport: Transport,
  counter: Duration,
  tapeSpeed: TapeSpeed,
  osdVisible: Boolean,
  pending: DeckButton?,
  failed: Boolean,
  rewindReminder: Boolean,
  tapeName: String?,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  val name = tapeName ?: stringResource(Res.string.player_untitled)
  val loaded = transport != Transport.Empty && transport != Transport.Loading
  val readout = if (loaded) counter.toCounter() else stringResource(Res.string.deck_readout_empty)

  Ground(Ground.Night, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .safeDrawingPadding()
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      Header(name)
      Television(
        modifier = Modifier.fillMaxWidth(),
        on = transport != Transport.Empty || failed,
      ) {
        Picture(
          transport = transport,
          loaded = loaded,
          failed = failed,
          picture = picture,
        )
        ScreenText(
          transport = transport,
          readout = readout,
          tapeSpeed = tapeSpeed,
          visible = osdVisible,
          failed = failed,
        )
      }
      Box {
        Deck(
          readout = readout,
          modifier = Modifier.fillMaxWidth(),
          tape = DeckTape(name, SleeveColor.Magenta).takeIf { transport != Transport.Empty },
        )
        if (rewindReminder) {
          Sticker(
            text = stringResource(Res.string.player_rewind_reminder),
            modifier = Modifier.align(Alignment.CenterEnd),
            size = StickerSize.Small,
          )
        }
      }
      TransportBar(
        onCommand = { button -> dispatcher(PlayerAction.Press(button)) },
        modifier = Modifier.fillMaxWidth(),
        active = transport.activeButton,
        pending = pending?.transportButton,
        enabled = transport != Transport.Empty,
        onHold = { button, held -> dispatcher(PlayerAction.Hold(button, held)) },
      )
      Button(
        text = Res.string.player_export,
        onClick = {},
        size = ButtonSize.Large,
        enabled = false,
        fullWidth = true,
      )
      Button(
        text = Res.string.action_eject,
        onClick = dispatcher.rememberRelay(PlayerAction.Eject),
        variant = ButtonVariant.Outline,
        fullWidth = true,
        leadingIcon = Icons.Eject,
      )
    }
  }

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

@Composable
private fun Header(name: String) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Tag(Res.string.player_now_playing)
    Text(
      text = name,
      modifier = Modifier.weight(1f),
      style = Theme.typography.title,
      overflow = TextOverflow.Ellipsis,
      maxLines = 1,
    )
    IconButton(
      icon = Icons.Rename,
      contentDescription = stringResource(Res.string.action_rename),
      onClick = {},
      enabled = false,
    )
  }
}

/**
 * The live picture stays in place from the moment the tape is threaded, and the blue screen is
 * drawn over it when the deck has no picture to give. Taking the picture out instead would rebuild
 * the platform surface on every stop and play.
 */
@Composable
private fun Picture(
  transport: Transport,
  loaded: Boolean,
  failed: Boolean,
  picture: @Composable (Modifier) -> Unit,
) {
  if (loaded) picture(Modifier.fillMaxSize())
  if (!transport.showsPicture || failed) BlueScreen(Modifier.fillMaxSize())
}

@Composable
private fun ScreenText(
  transport: Transport,
  readout: String,
  tapeSpeed: TapeSpeed,
  visible: Boolean,
  failed: Boolean,
) {
  val mode = transport.osd
  when {
    failed -> {
      OsdOverlay(Modifier.fillMaxSize(), topLeft = stringResource(Res.string.osd_no_signal))
    }
    visible && mode != null -> {
      OsdOverlay(
        modifier = Modifier.fillMaxSize(),
        topLeft = stringResource(mode),
        topRight = stringResource(tapeSpeed.osd),
        bottomLeft = readout,
      )
    }
  }
}
