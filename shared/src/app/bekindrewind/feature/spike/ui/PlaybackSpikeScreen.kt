package app.bekindrewind.feature.spike.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.rememberVideoPicker
import app.bekindrewind.core.platform.media.PictureScale
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.core.platform.media.TapePicture
import app.bekindrewind.core.platform.media.TapePlayer
import app.bekindrewind.core.platform.media.TapePlayerEvent
import app.bekindrewind.core.platform.media.TapePlayerPhase
import app.bekindrewind.core.platform.media.TapePlayerState
import app.bekindrewind.core.platform.media.VideoProber
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.osd_fast_forward
import app.bekindrewind.resources.osd_no_signal
import app.bekindrewind.resources.osd_pause
import app.bekindrewind.resources.osd_play
import app.bekindrewind.resources.osd_rewind
import app.bekindrewind.resources.osd_stop
import app.bekindrewind.resources.spike_failed
import app.bekindrewind.resources.spike_gallery
import app.bekindrewind.resources.spike_pick
import app.bekindrewind.resources.spike_title
import app.bekindrewind.ui.components.BlueScreen
import app.bekindrewind.ui.components.OsdOverlay
import app.bekindrewind.ui.components.Television
import app.bekindrewind.ui.components.TransportBar
import app.bekindrewind.ui.components.TransportButton
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonSize
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private const val SearchRate = 3f
private const val HeldSearchRate = 7f
private val CounterTick = 250.milliseconds

/**
 * Plays one picked video with the VHS look inside the television (roadmap spike 0.2). It is
 * throwaway: it drives the player directly, with no deck and no Model, and goes when the player
 * screen exists.
 */
@Composable
internal fun PlaybackSpikeScreen(
  newPlayer: (CoroutineScope) -> TapePlayer,
  prober: VideoProber,
  onOpenGallery: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val player = remember { newPlayer(scope) }
  DisposableEffect(player) { onDispose(player::close) }

  val state by player.state.collectAsState()
  val position by remember(player) { player.position(CounterTick) }.collectAsState(Duration.ZERO)
  var failed by remember { mutableStateOf(false) }

  LaunchedEffect(player) {
    player.events.collect { event ->
      when (event) {
        is TapePlayerEvent.ShuttleReachedEdge, is TapePlayerEvent.Ended -> player.pause()
        is TapePlayerEvent.Failed -> failed = true
        TapePlayerEvent.FirstFrameShown, is TapePlayerEvent.SeekCompleted -> Unit
      }
    }
  }

  val picker =
    rememberVideoPicker { video ->
      scope.launch { failed = !player.open(video, prober) }
    }

  Ground(Ground.Night, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .safeDrawingPadding()
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.lg),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
    ) {
      Text(Res.string.spike_title, style = Theme.typography.title)
      Television(
        modifier = Modifier.fillMaxWidth(),
        on = state.phase != TapePlayerPhase.Empty || failed,
      ) {
        if (state.showsPicture && !failed) {
          TapePicture(player, Modifier.fillMaxSize(), PictureScale.Crop)
        } else {
          BlueScreen(Modifier.fillMaxSize())
        }
        OsdOverlay(
          modifier = Modifier.fillMaxSize(),
          topLeft = stringResource(if (failed) Res.string.osd_no_signal else state.osd),
          bottomLeft = position.takeIf { state.showsPicture }?.toCounter(),
        )
      }
      TransportBar(
        onCommand = { button -> player.press(button, state) },
        modifier = Modifier.fillMaxWidth(),
        active = state.activeButton,
        enabled = state.showsPicture,
        onHold = { button, held -> player.hold(button, held) },
      )
      if (failed) {
        Text(Res.string.spike_failed, color = Theme.colors.danger)
      }
      Button(
        text = Res.string.spike_pick,
        onClick = picker::pick,
        size = ButtonSize.Large,
        fullWidth = true,
        leadingIcon = Icons.Add,
      )
      Button(
        text = Res.string.spike_gallery,
        onClick = onOpenGallery,
        variant = ButtonVariant.Outline,
        fullWidth = true,
      )
    }
  }
}

private suspend fun TapePlayer.open(
  video: VideoRef,
  prober: VideoProber,
): Boolean {
  if (prober.probe(video) !is ProbeOutcome.Playable) return false
  if (load(video, VhsLook()) != null) return false
  play()
  return true
}

private fun TapePlayer.press(
  button: TransportButton,
  state: TapePlayerState,
) {
  when (button) {
    TransportButton.Play -> {
      play()
    }
    TransportButton.Pause -> {
      pause()
    }
    TransportButton.Stop -> {
      pause()
      seekTo(Duration.ZERO)
    }
    TransportButton.Rewind -> {
      search(-SearchRate, state)
    }
    TransportButton.FastForward -> {
      search(SearchRate, state)
    }
  }
}

private fun TapePlayer.search(
  rate: Float,
  state: TapePlayerState,
) {
  if (state.shuttleRate == rate) endShuttle() else beginShuttle(rate)
}

private fun TapePlayer.hold(
  button: TransportButton,
  held: Boolean,
) {
  val direction = if (button == TransportButton.Rewind) -1f else 1f
  beginShuttle(direction * if (held) HeldSearchRate else SearchRate)
}

private val TapePlayerState.showsPicture: Boolean
  get() = phase == TapePlayerPhase.Ready || phase == TapePlayerPhase.Ended

private val TapePlayerState.activeButton: TransportButton?
  get() {
    val rate = shuttleRate
    return when {
      !showsPicture -> null
      rate != null && rate < 0f -> TransportButton.Rewind
      rate != null -> TransportButton.FastForward
      playing -> TransportButton.Play
      else -> TransportButton.Pause
    }
  }

private val TapePlayerState.osd: StringResource
  get() =
    when (activeButton) {
      TransportButton.Rewind -> Res.string.osd_rewind
      TransportButton.FastForward -> Res.string.osd_fast_forward
      TransportButton.Play -> Res.string.osd_play
      TransportButton.Pause -> Res.string.osd_pause
      TransportButton.Stop, null -> Res.string.osd_stop
    }

private fun Duration.toCounter(): String =
  toComponents { hours, minutes, seconds, _ ->
    "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
  }
