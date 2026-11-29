package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pocketvcr.ui.hardware.television.BlueScreen
import com.pocketvcr.ui.hardware.television.NoiseBarOverlay

/**
 * The live picture stays in place from the moment the tape is threaded, and the blue screen is
 * drawn over it when the deck has no picture to give. Taking the picture out instead would rebuild
 * the platform surface on every stop and play.
 */
@Composable
internal fun BoxScope.TubePicture(
  tube: PlayerTube,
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
}
