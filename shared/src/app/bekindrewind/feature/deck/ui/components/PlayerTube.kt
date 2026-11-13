package app.bekindrewind.feature.deck.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.bekindrewind.core.domain.deck.Settle
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.feature.deck.ui.PlayerAction
import app.bekindrewind.feature.deck.ui.osd
import app.bekindrewind.feature.deck.ui.searchRateLabel
import app.bekindrewind.feature.deck.ui.trackingGraph
import app.bekindrewind.feature.deck.ui.windLabel
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_fullscreen
import app.bekindrewind.resources.osd_no_signal
import app.bekindrewind.resources.osd_tracking
import app.bekindrewind.resources.player_display
import app.bekindrewind.ui.components.BlueScreen
import app.bekindrewind.ui.components.NoiseBarOverlay
import app.bekindrewind.ui.components.NoiseBars
import app.bekindrewind.ui.components.OsdOverlay
import app.bekindrewind.ui.components.Television
import app.bekindrewind.ui.components.TelevisionArrangement
import app.bekindrewind.ui.components.TelevisionControls
import app.bekindrewind.ui.components.osd
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration

/** What the television's tube shows. */
@Immutable
internal data class Tube(
  val transport: Transport,
  val loaded: Boolean,
  val failed: Boolean,
  val readout: String,
  val tapeSpeed: TapeSpeed,
  val osdVisible: Boolean,
  /** The DISPLAY key is on. */
  val displayAlways: Boolean,
  /** The tape speed shows alone in the corner for a moment. */
  val speedShown: Boolean,
  /** The deck has shown a frame, so a stopped tape has one to show. */
  val frameShown: Boolean,
  val searchRate: Float?,
  val settle: Settle?,
  val settleLength: Duration,
  val settleStartedAt: ComparableTimeMark?,
  val tracking: Float,
  /** The tracking knob is being turned, so the display shows where it is. */
  val trackingShown: Boolean,
  val wear: Float,
  val noise: NoiseBars?,
) {
  /**
   * A stopped tape shows its frame once there is one, so there is no black flash at the start. The
   * blue screen is for an empty or loading deck and for full-speed winding.
   */
  val showsPicture: Boolean
    get() =
      !failed &&
        when (transport) {
          Transport.Playing, Transport.Paused, Transport.Cue, Transport.Review -> true
          Transport.Stopped -> frameShown
          Transport.Empty, Transport.Loading, Transport.FastForward, Transport.Rewind, Transport.Ejecting -> false
        }

  val lockingIn: Boolean
    get() = settle == Settle.LockIn && transport == Transport.Playing && showsPicture

  val bouncing: Boolean
    get() = settle == Settle.Search && showsPicture

  val headSwitching: Boolean
    get() = transport == Transport.Playing && showsPicture
}

/**
 * The noise a 2-head deck lays over its picture: the bars that roll off as play locks in, a scramble
 * while the servo re-locks leaving search, the bars of picture search, and the one bar of pause.
 */
internal fun pictureNoise(
  transport: Transport,
  searchRate: Float?,
  settle: Settle?,
): NoiseBars? =
  when {
    !(transport.showsPicture || transport == Transport.Stopped) -> null
    settle == Settle.LockIn -> NoiseBars.LockIn
    settle != null -> NoiseBars.Scramble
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
  val controls =
    remember(tube.tracking, tube.wear, tube.tapeSpeed, tube.loaded, dispatcher) {
      TelevisionControls(
        tracking = tube.tracking,
        wear = tube.wear,
        tapeSpeed = tube.tapeSpeed,
        onTracking = { dispatcher(PlayerAction.SetTracking(it)) },
        onWear = { dispatcher(PlayerAction.SetWear(it)) },
        onTapeSpeed = { dispatcher(PlayerAction.SetTapeSpeed(it)) },
        enabled = tube.loaded,
      )
    }
  Television(
    modifier = modifier,
    arrangement = arrangement,
    on = tube.transport != Transport.Empty || tube.failed,
    controls = controls,
    overlay = {
      if (tube.loaded) {
        Row(
          modifier = Modifier.align(Alignment.BottomEnd).padding(Theme.spacing.sm),
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DisplayKey(on = tube.displayAlways, onClick = dispatcher.rememberRelay(PlayerAction.Display))
          IconButton(
            icon = Icons.Fullscreen,
            contentDescription = stringResource(Res.string.action_fullscreen),
            onClick = dispatcher.rememberRelay(PlayerAction.Fullscreen(true)),
          )
        }
      }
    },
  ) {
    TubePicture(tube, picture)
    Box(
      Modifier
        .matchParentSize()
        .pointerInput(dispatcher) { detectTapGestures { dispatcher(PlayerAction.FlashDisplay) } },
    )
  }
}

/** The DISPLAY key of a deck's remote, lit while the on-screen display is held up. */
@Composable
internal fun DisplayKey(
  on: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Button(
    text = Res.string.player_display,
    onClick = onClick,
    modifier = modifier.semantics { selected = on },
    variant = if (on) ButtonVariant.Highlight else ButtonVariant.Primary,
    size = ButtonSize.Small,
  )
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
  val progress = rememberSettleProgress(tube.settleStartedAt, tube.settleLength, tube.settle != null)
  Box(Modifier.matchParentSize().pictureShake(tube.bouncing, tube.lockingIn, progress)) {
    if (tube.loaded) picture(Modifier.matchParentSize())
    if (!tube.showsPicture) {
      BlueScreen(Modifier.matchParentSize())
    } else {
      if (tube.noise != null) NoiseBarOverlay(tube.noise, Modifier.matchParentSize())
      PictureGlitch(tube.headSwitching, tube.lockingIn, progress, Modifier.matchParentSize())
    }
  }

  val mode = tube.transport.osd
  when {
    tube.failed -> {
      OsdOverlay(Modifier.matchParentSize(), topLeft = stringResource(Res.string.osd_no_signal))
    }
    tube.trackingShown && tube.showsPicture -> {
      OsdOverlay(
        modifier = Modifier.matchParentSize(),
        topLeft = stringResource(Res.string.osd_tracking),
        belowTopLeft = trackingGraph(tube.tracking),
      )
    }
    tube.osdVisible && mode != null -> {
      val rate = tube.searchRate?.takeIf { tube.transport.searching }?.let(::searchRateLabel)
      OsdOverlay(
        modifier = Modifier.matchParentSize(),
        topLeft = if (rate != null) stringResource(rate.first, rate.second) else stringResource(mode),
        topRight = stringResource(tube.tapeSpeed.osd),
        bottomLeft = tube.readout,
        centre = tube.transport.windLabel?.let { stringResource(it) },
      )
    }
    tube.speedShown -> {
      OsdOverlay(Modifier.matchParentSize(), topRight = stringResource(tube.tapeSpeed.osd))
    }
  }
}
