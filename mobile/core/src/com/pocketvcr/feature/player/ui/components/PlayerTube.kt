package com.pocketvcr.feature.player.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.pocketvcr.core.model.deck.ServoSettle
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.feature.player.ui.PictureSlide
import com.pocketvcr.feature.player.ui.PlayerAction
import com.pocketvcr.feature.player.ui.PlayerZoomKey
import com.pocketvcr.feature.player.ui.RemoteIndex
import com.pocketvcr.feature.player.ui.TapeIdent
import com.pocketvcr.ui.hardware.remote.RemoteControls
import com.pocketvcr.ui.hardware.television.NoiseBars
import dev.stateholder.dispatcher.Dispatcher
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration

/**
 * Describes what the television's tube shows of the picture. It changes with the deck's mode, not with the counter or
 * the remote's keys, which are in [PlayerOsd] and [RemoteControls], so a tick or a press leaves the picture alone.
 */
@Immutable
internal data class PlayerTube(
  val transport: Transport,
  /**
   * Off with no tape in, and until the television has landed in the takeover.
   */
  val on: Boolean,
  val loaded: Boolean,
  val failed: Boolean,
  val frameShown: Boolean,
  val settle: ServoSettle?,
  val settleLength: Duration,
  val settleStartedAt: ComparableTimeMark?,
  val noise: NoiseBars?,
  val slide: PictureSlide? = null,
  val zoom: PlayerZoomKey = PlayerZoomKey.Off,
  val ident: TapeIdent = TapeIdent.None,
  val identStartedAt: ComparableTimeMark? = null,
  /**
   * The picture's videos are being read again after the player was out of sight.
   */
  val pictureAway: Boolean = false,
) {
  /**
   * A stopped tape shows its frame once there is one, so there is no black flash at the start. The
   * blue screen is for an empty or loading deck and for full-speed winding.
   */
  val showsPicture: Boolean
    get() =
      !failed &&
        !pictureAway &&
        when (transport) {
          Transport.Playing, Transport.Paused, Transport.Cue, Transport.Review -> true
          Transport.Stopped -> frameShown
          Transport.Empty, Transport.Loading, Transport.FastForward, Transport.Rewind, Transport.Ejecting -> false
        }

  val lockingIn: Boolean
    get() = settle == ServoSettle.LockIn && transport == Transport.Playing && showsPicture

  val bouncing: Boolean
    get() = settle == ServoSettle.Search && showsPicture

  val jittering: Boolean
    get() = transport == Transport.Playing && showsPicture
}

internal fun pictureNoise(
  transport: Transport,
  searchRate: Float?,
  settle: ServoSettle?,
): NoiseBars? =
  when {
    !(transport.showsPicture || transport == Transport.Stopped) -> null
    settle == ServoSettle.LockIn -> NoiseBars.LockIn
    settle != null -> NoiseBars.Scramble
    transport.searching -> searchRate?.let(NoiseBars::search)
    transport == Transport.Paused -> NoiseBars.Pause
    else -> null
  }

@Composable
internal fun rememberRemoteControls(
  look: VhsLook,
  enabled: Boolean,
  index: RemoteIndex,
  dispatcher: Dispatcher<PlayerAction>,
  dateStamp: Boolean = true,
  displayAlways: Boolean = false,
  zoom: PlayerZoomKey = PlayerZoomKey.Off,
): RemoteControls =
  remember(look.tracking, look.wear, look.tapeSpeed, enabled, index, dispatcher, dateStamp, displayAlways, zoom) {
    RemoteControls(
      tracking = look.tracking,
      wear = look.wear,
      tapeSpeed = look.tapeSpeed,
      onTracking = { dispatcher(PlayerAction.SetTracking(it)) },
      onWear = { dispatcher(PlayerAction.SetWear(it)) },
      onTapeSpeed = { dispatcher(PlayerAction.SetTapeSpeed(it)) },
      onReset = { dispatcher(PlayerAction.ResetLook) },
      onIndexBack = { dispatcher(PlayerAction.Index(forward = false)) },
      onIndexForward = { dispatcher(PlayerAction.Index(forward = true)) },
      indexNumber = index.number,
      indexLive = index.live,
      enabled = enabled,
      dateStamp = dateStamp,
      onDateStamp = { dispatcher(PlayerAction.SetDateStamp(it)) },
      displayAlways = displayAlways,
      onDisplay = { dispatcher(PlayerAction.Display) },
      zoom = zoom == PlayerZoomKey.On,
      zoomLive = zoom != PlayerZoomKey.Dead,
      onZoom = { dispatcher(PlayerAction.Zoom) },
      onPutAway = { dispatcher(PlayerAction.Remote(false)) },
    )
  }
