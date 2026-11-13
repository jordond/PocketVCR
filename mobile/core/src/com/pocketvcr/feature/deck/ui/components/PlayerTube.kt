package com.pocketvcr.feature.deck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.domain.deck.Settle
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.feature.deck.ui.PlayerAction
import com.pocketvcr.feature.deck.ui.osd
import com.pocketvcr.feature.deck.ui.searchRateLabel
import com.pocketvcr.feature.deck.ui.trackingGraph
import com.pocketvcr.feature.deck.ui.windLabel
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_fullscreen
import com.pocketvcr.resources.osd_no_signal
import com.pocketvcr.resources.osd_tracking
import com.pocketvcr.resources.player_display
import com.pocketvcr.ui.components.BlueScreen
import com.pocketvcr.ui.components.NoiseBarOverlay
import com.pocketvcr.ui.components.NoiseBars
import com.pocketvcr.ui.components.OsdOverlay
import com.pocketvcr.ui.components.Television
import com.pocketvcr.ui.components.TelevisionArrangement
import com.pocketvcr.ui.components.TelevisionControls
import com.pocketvcr.ui.components.osd
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.theme.Theme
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

private fun previewTube(
  transport: Transport,
  failed: Boolean = false,
  osdVisible: Boolean = true,
  displayAlways: Boolean = false,
  searchRate: Float? = null,
  settle: Settle? = null,
  trackingShown: Boolean = false,
) = Tube(
  transport = transport,
  loaded = transport != Transport.Empty && transport != Transport.Loading,
  failed = failed,
  readout = "0:12:34",
  tapeSpeed = TapeSpeed.SP,
  osdVisible = osdVisible,
  displayAlways = displayAlways,
  speedShown = false,
  frameShown = true,
  searchRate = searchRate,
  settle = settle,
  settleLength = Duration.ZERO,
  settleStartedAt = null,
  tracking = 0.25f,
  trackingShown = trackingShown,
  wear = 0.4f,
  noise = pictureNoise(transport, searchRate, settle),
)

@Composable
private fun PreviewPicture(modifier: Modifier) {
  Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF2E6F95), Color(0xFFE0A458), Color(0xFF8C2F39)))))
}

private class TubeProvider : PreviewParameterProvider<Tube> {
  override val values =
    sequenceOf(
      previewTube(Transport.Playing, displayAlways = true),
      previewTube(Transport.Paused),
      previewTube(Transport.Cue, searchRate = 5f),
      previewTube(Transport.Playing, trackingShown = true),
      previewTube(Transport.Rewind),
      previewTube(Transport.Stopped, failed = true),
      previewTube(Transport.Empty),
    )
}

@Preview
@Composable
private fun PlayerTelevisionPreview(
  @PreviewParameter(TubeProvider::class) tube: Tube,
) {
  Theme {
    PlayerTelevision(
      tube = tube,
      arrangement = TelevisionArrangement.Portrait,
      picture = { PreviewPicture(it) },
      dispatcher = {},
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md),
    )
  }
}

@Preview(widthDp = 640)
@Composable
private fun PlayerTelevisionLandscapePreview(
  @PreviewParameter(TubeProvider::class) tube: Tube,
) {
  Theme {
    PlayerTelevision(
      tube = tube,
      arrangement = TelevisionArrangement.Landscape,
      picture = { PreviewPicture(it) },
      dispatcher = {},
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md).height(320.dp),
    )
  }
}
