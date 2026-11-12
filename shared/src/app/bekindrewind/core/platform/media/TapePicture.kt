package app.bekindrewind.core.platform.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.bekindrewind.core.platform.media.filmstrip.FilmstripTapePlayer
import dev.jordond.filmstrip.compose.VideoContentScale
import dev.jordond.filmstrip.compose.VideoSurface

enum class PictureScale {
  /** The whole picture, with bars where its shape differs from the space. */
  Fit,

  /** The space filled, with the picture's edges cut off. */
  Crop,
}

/**
 * The live picture of [player]. This is the only composable that touches filmstrip's surface, so
 * that nothing above this package imports filmstrip.
 *
 * On Android and iOS the picture is a platform surface under the Compose content: it is always an
 * upright rectangle, and it cannot be clipped, faded or transformed. Draw over it instead. A player
 * that is not filmstrip's, such as a fake, shows nothing.
 *
 * A fitted picture is laid out at its own [aspect], its width over its height, so the surface is
 * never larger than the picture: what a surface shows around a picture differs by platform, and on
 * iOS it is white.
 */
@Composable
fun TapePicture(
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
