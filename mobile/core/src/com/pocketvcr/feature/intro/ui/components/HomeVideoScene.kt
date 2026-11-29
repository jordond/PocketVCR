package com.pocketvcr.feature.intro.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

internal const val SceneAspectRatio = 4f / 3f

private const val SunX = 0.72f
private const val SunY = 0.3f
private const val SunRadius = 0.14f
private const val SunTravel = 0.06f
private const val BackHillX = 0.2f
private const val BackHillY = 1.1f
private const val BackHillRadius = 0.6f
private const val FrontHillX = 0.85f
private const val FrontHillY = 1.35f
private const val FrontHillRadius = 0.75f
private const val HillTravel = 0.03f
private const val PlayRadius = 0.2f
private const val PlayGlyphShare = 0.55f
private const val PlayGlyphNudge = 0.12f

@Immutable
private class SceneColors(
  val sky: Color,
  val sun: Color,
  val backHill: Color,
  val frontHill: Color,
  val glyphDisc: Color,
  val glyph: Color,
)

/**
 * [sun] and [hills] each run from -1 to 1 and are read while drawing.
 */
@Immutable
internal class SceneMotion(
  val sun: () -> Float = { 0f },
  val hills: () -> Float = { 0f },
) {
  companion object {
    val Still = SceneMotion()
  }
}

@Composable
internal fun HomeVideoScene(
  modifier: Modifier = Modifier,
  framed: Boolean = true,
  shape: Shape = Theme.shapes.sm,
  motion: SceneMotion = SceneMotion.Still,
) {
  val colors = Theme.colors
  val scene =
    remember(colors) {
      SceneColors(
        sky = colors.surface,
        sun = colors.highlight,
        backHill = colors.secondary,
        frontHill = colors.primary,
        glyphDisc = colors.outline,
        glyph = colors.ground,
      )
    }
  val borderWidth = Theme.borders.regular
  val outline = colors.outline
  Box(
    modifier =
      modifier
        .then(
          if (framed) {
            Modifier
              .aspectRatio(SceneAspectRatio)
              .clip(shape)
              .border(borderWidth, outline, shape)
          } else {
            Modifier
          },
        ).clipToBounds()
        .drawBehind { drawScene(scene, motion) },
  )
}

private fun DrawScope.drawScene(
  colors: SceneColors,
  motion: SceneMotion,
) {
  val slide = motion.hills() * HillTravel
  drawRect(colors.sky)
  drawCircle(
    color = colors.sun,
    radius = size.height * SunRadius,
    center = at(SunX, SunY - motion.sun() * SunTravel),
  )
  drawCircle(colors.backHill, radius = size.width * BackHillRadius, center = at(BackHillX - slide, BackHillY))
  drawCircle(colors.frontHill, radius = size.width * FrontHillRadius, center = at(FrontHillX + slide, FrontHillY))
  val centre = at(0.5f, 0.5f)
  val radius = size.height * PlayRadius
  drawCircle(colors.glyphDisc, radius = radius, center = centre)
  drawPath(playTriangle(centre, radius * PlayGlyphShare), colors.glyph)
}

private fun DrawScope.at(
  x: Float,
  y: Float,
): Offset = Offset(size.width * x, size.height * y)

private fun playTriangle(
  centre: Offset,
  half: Float,
): Path =
  Path().apply {
    val left = centre.x - half + half * PlayGlyphNudge
    moveTo(left, centre.y - half)
    lineTo(left + half * 2f, centre.y)
    lineTo(left, centre.y + half)
    close()
  }

private class PreviewHomeVideoScene(
  val ground: Ground,
  val framed: Boolean = true,
)

private class HomeVideoSceneProvider : PreviewParameterProvider<PreviewHomeVideoScene> {
  override val values =
    sequenceOf(
      PreviewHomeVideoScene(Ground.Takeover),
      PreviewHomeVideoScene(Ground.Takeover, framed = false),
      PreviewHomeVideoScene(Ground.Night),
    )
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun HomeVideoScenePreview(
  @PreviewParameter(HomeVideoSceneProvider::class) scene: PreviewHomeVideoScene,
) {
  PreviewTheme(scene.ground, fillWindow = false) {
    HomeVideoScene(Modifier.fillMaxWidth(), framed = scene.framed)
  }
}
