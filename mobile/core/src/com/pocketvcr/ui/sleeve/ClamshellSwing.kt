package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.offsetShadow

// The lid is edge on at a quarter turn.
private const val EdgeOn = 90f

// Sets the camera this many lids' widths away, so the open edge grows only a little as it swings past the viewer.
private const val CameraWidths = 5f

// The camera's distance is in inches of 72 pixels on every platform.
private const val CameraDistanceUnit = 72f

/**
 * Draws the members' case's lid turned [angle] degrees open on the spine's hinge, its left edge: the front with
 * [print] up to a quarter turn, and its plain inside past it. Give it the shut case's size. [angle] is read while
 * drawing, [more] marks the front as [ClamshellCase] does, and [onWindowBounds] gets the picture window as it does.
 */
@Composable
internal fun SwingingLid(
  print: SleevePrint,
  angle: () -> Float,
  modifier: Modifier = Modifier,
  more: SleeveMore = SleeveMore.Glyph,
  onWindowBounds: ((Rect) -> Unit)? = null,
) {
  val inside by remember(angle) { derivedStateOf { angle() > EdgeOn } }
  val picture = print.picture
  Box(
    modifier.graphicsLayer {
      transformOrigin = TransformOrigin(0f, 0.5f)
      rotationY = -angle()
      cameraDistance = CameraWidths * size.width / CameraDistanceUnit
    },
  ) {
    if (inside) {
      // Turned over, the lid reads backwards, so its inside is drawn mirrored to read hinged on the right.
      ClamshellLid(Modifier.fillMaxSize().graphicsLayer { scaleX = -1f })
    } else {
      ClamshellCase(
        print = print,
        modifier = Modifier.fillMaxSize(),
        elevation = Theme.elevation.none,
        more = more,
        onWindowBounds = onWindowBounds,
        thumbnail =
          if (picture != null) {
            { Image(bitmap = picture, contentDescription = null, contentScale = ContentScale.Crop) }
          } else {
            null
          },
      )
    }
  }
}

/**
 * Draws the open case's tray, which the tape stands in, with the case's magenta shadow. Give it the shut case's size.
 */
@Composable
internal fun OpenTray(modifier: Modifier = Modifier) {
  ProvideGround(Ground.Paper) {
    ClamshellTray(modifier.offsetShadow(Theme.elevation.md, rememberClamshellTrayShape(), Theme.colors.primary))
  }
}

/**
 * Draws the members' case on [print] in the shut case's place, its lid [angle] degrees open over the tape standing in
 * the tray, without a shadow. The open lid draws past the left edge rather than taking room. [angle] is read while
 * drawing.
 */
@Composable
internal fun SwingingCase(
  print: SleevePrint,
  angle: () -> Float,
  modifier: Modifier = Modifier,
) {
  Box(modifier) {
    ProvideGround(Ground.Paper) {
      ClamshellTapeTray(print.name, print.sleeveColor, Modifier.fillMaxSize())
    }
    SwingingLid(print = print, angle = angle, modifier = Modifier.fillMaxSize(), more = SleeveMore.None)
  }
}

private class SwingAngleProvider : PreviewParameterProvider<Float> {
  override val values = sequenceOf(0f, 60f, 110f)
}

@Preview
@Composable
private fun SwingingCasePreview(
  @PreviewParameter(SwingAngleProvider::class) angle: Float,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    val height = Theme.sizes.sleeveSample
    SwingingCase(
      print =
        SleevePrint(
          name = "Lake weekend",
          secondLine = "Aug 14, 2024",
          duration = "31 sec",
          sleeveColor = SleeveColor.Teal,
          picture = null,
        ),
      angle = { angle },
      modifier = Modifier.padding(Theme.spacing.xl).size(height * ClamshellAspectRatio, height),
    )
  }
}
