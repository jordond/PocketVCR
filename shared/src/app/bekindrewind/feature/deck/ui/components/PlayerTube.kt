package app.bekindrewind.feature.deck.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.feature.deck.ui.PlayerAction
import app.bekindrewind.feature.deck.ui.osd
import app.bekindrewind.feature.deck.ui.trackingGraph
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_fullscreen
import app.bekindrewind.resources.osd_no_signal
import app.bekindrewind.resources.osd_tracking
import app.bekindrewind.ui.components.BlueScreen
import app.bekindrewind.ui.components.NoiseBarOverlay
import app.bekindrewind.ui.components.NoiseBars
import app.bekindrewind.ui.components.OsdOverlay
import app.bekindrewind.ui.components.Television
import app.bekindrewind.ui.components.TelevisionArrangement
import app.bekindrewind.ui.components.osd
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/** What the television's tube shows. */
@Immutable
internal data class Tube(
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
internal fun pictureNoise(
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

@Composable
internal fun PlayerTelevision(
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
internal fun BoxScope.TubePicture(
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
