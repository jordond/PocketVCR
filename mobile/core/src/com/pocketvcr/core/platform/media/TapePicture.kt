package com.pocketvcr.core.platform.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pocketvcr.core.platform.media.filmstrip.FilmstripTapePlayer
import dev.jordond.filmstrip.compose.VideoContentScale
import dev.jordond.filmstrip.compose.VideoSurface

internal enum class PictureScale {
  // Bars where the picture's shape differs from the space.
  Fit,

  // The picture's edges are cut off.
  Crop,
}

/**
 * Shows [player]'s live picture, the only composable that touches filmstrip's surface. On Android and iOS
 * the picture is a platform surface under the Compose content, an upright rectangle that cannot be
 * clipped, faded or transformed, so draw over it instead. A fake player shows nothing.
 *
 * A fitted picture is laid out at its own [aspect], width over height, so the surface is never larger
 * than the picture: what a surface shows around it differs by platform, and on iOS it is white.
 */
@Composable
internal fun TapePicture(
  player: TapePlayer,
  aspect: Float,
  modifier: Modifier = Modifier,
  scale: PictureScale = PictureScale.Fit,
) {
  val filmstripPlayer = player as? FilmstripTapePlayer ?: return
  val surface = filmstripPlayer.player.collectAsState().value ?: return
  Box(modifier, contentAlignment = Alignment.Center) {
    VideoSurface(
      player = surface,
      modifier = if (scale == PictureScale.Fit) Modifier.aspectRatio(aspect) else Modifier.matchParentSize(),
      contentScale =
        when (scale) {
          PictureScale.Fit -> VideoContentScale.Fit
          PictureScale.Crop -> VideoContentScale.Crop
        },
    )
  }
}
