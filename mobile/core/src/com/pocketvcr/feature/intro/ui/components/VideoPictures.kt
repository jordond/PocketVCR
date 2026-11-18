package com.pocketvcr.feature.intro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pocketvcr.ui.theme.Colors
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors

/** Which of the theme's colours a part of a [VideoPicture] is painted in. */
private enum class PictureColor {
  Primary,
  Secondary,
  Highlight,
  Surface,
  Outline,
  Sand,
  Dusk,
  Lagoon,
  ;

  fun of(colors: Colors): Color =
    when (this) {
      Primary -> colors.primary
      Secondary -> colors.secondary
      Highlight -> colors.highlight
      Surface -> colors.surface
      Outline -> colors.outline
      Sand -> Ground.Paper.colors.ground
      Dusk -> Ground.Night.colors.surface
      Lagoon -> Ground.Night.colors.secondary
    }
}

/** One shape of a [VideoPicture], placed in shares of the picture's width (x) and height (y). */
@Immutable
private sealed interface Mark {
  val color: PictureColor

  /** A disc whose radius is a share of the picture's height. */
  data class Disc(
    override val color: PictureColor,
    val x: Float,
    val y: Float,
    val radius: Float,
  ) : Mark

  data class Block(
    override val color: PictureColor,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
  ) : Mark

  data class Oval(
    override val color: PictureColor,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
  ) : Mark

  data class Peak(
    override val color: PictureColor,
    val corners: List<Offset>,
  ) : Mark
}

private fun band(
  color: PictureColor,
  top: Float,
  bottom: Float = 1f,
): Mark = Mark.Block(color, left = 0f, top = top, right = 1f, bottom = bottom)

/**
 * The home videos that fly into the tape on the first card, each a different little scene drawn
 * from the theme's colours, so no two look alike.
 */
internal enum class VideoPicture(
  private val sky: PictureColor,
  private val marks: List<Mark>,
) {
  Sunset(
    sky = PictureColor.Primary,
    marks =
      listOf(
        Mark.Disc(PictureColor.Highlight, x = 0.5f, y = 0.62f, radius = 0.3f),
        band(PictureColor.Dusk, top = 0.62f),
        Mark.Block(PictureColor.Highlight, left = 0.3f, top = 0.71f, right = 0.7f, bottom = 0.75f),
        Mark.Block(PictureColor.Highlight, left = 0.4f, top = 0.83f, right = 0.6f, bottom = 0.87f),
      ),
  ),
  Beach(
    sky = PictureColor.Lagoon,
    marks =
      listOf(
        Mark.Disc(PictureColor.Highlight, x = 0.8f, y = 0.24f, radius = 0.13f),
        band(PictureColor.Secondary, top = 0.5f),
        band(PictureColor.Sand, top = 0.74f),
        Mark.Block(PictureColor.Outline, left = 0.29f, top = 0.5f, right = 0.32f, bottom = 0.86f),
        Mark.Peak(PictureColor.Primary, listOf(Offset(0.1f, 0.54f), Offset(0.305f, 0.3f), Offset(0.51f, 0.54f))),
      ),
  ),
  Birthday(
    sky = PictureColor.Dusk,
    marks =
      listOf(
        Mark.Block(PictureColor.Sand, left = 0.175f, top = 0.38f, right = 0.19f, bottom = 0.7f),
        Mark.Disc(PictureColor.Lagoon, x = 0.18f, y = 0.27f, radius = 0.14f),
        Mark.Block(PictureColor.Sand, left = 0.835f, top = 0.3f, right = 0.85f, bottom = 0.6f),
        Mark.Disc(PictureColor.Primary, x = 0.84f, y = 0.2f, radius = 0.12f),
        Mark.Block(PictureColor.Primary, left = 0.3f, top = 0.6f, right = 0.7f, bottom = 0.92f),
        Mark.Block(PictureColor.Surface, left = 0.3f, top = 0.56f, right = 0.7f, bottom = 0.66f),
        Mark.Block(PictureColor.Surface, left = 0.48f, top = 0.36f, right = 0.52f, bottom = 0.56f),
        Mark.Disc(PictureColor.Highlight, x = 0.5f, y = 0.29f, radius = 0.07f),
      ),
  ),
  Pet(
    sky = PictureColor.Highlight,
    marks =
      listOf(
        band(PictureColor.Secondary, top = 0.82f),
        Mark.Block(PictureColor.Outline, left = 0.66f, top = 0.42f, right = 0.71f, bottom = 0.8f),
        Mark.Oval(PictureColor.Outline, left = 0.32f, top = 0.52f, right = 0.72f, bottom = 0.86f),
        Mark.Disc(PictureColor.Outline, x = 0.36f, y = 0.46f, radius = 0.15f),
        Mark.Peak(PictureColor.Outline, listOf(Offset(0.25f, 0.42f), Offset(0.28f, 0.2f), Offset(0.36f, 0.34f))),
        Mark.Peak(PictureColor.Outline, listOf(Offset(0.36f, 0.34f), Offset(0.44f, 0.2f), Offset(0.47f, 0.42f))),
      ),
  ),
  ;

  internal fun DrawScope.draw(colors: Colors) {
    drawRect(sky.of(colors))
    marks.forEach { drawMark(it, it.color.of(colors)) }
  }
}

private fun DrawScope.drawMark(
  mark: Mark,
  color: Color,
) {
  when (mark) {
    is Mark.Disc -> {
      drawCircle(color, radius = size.height * mark.radius, center = at(mark.x, mark.y))
    }
    is Mark.Block -> {
      drawRect(color, topLeft = at(mark.left, mark.top), size = across(mark.left, mark.top, mark.right, mark.bottom))
    }
    is Mark.Oval -> {
      drawOval(color, topLeft = at(mark.left, mark.top), size = across(mark.left, mark.top, mark.right, mark.bottom))
    }
    is Mark.Peak -> {
      val path =
        Path().apply {
          mark.corners.forEachIndexed { index, corner ->
            val point = at(corner.x, corner.y)
            if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
          }
          close()
        }
      drawPath(path, color)
    }
  }
}

private fun DrawScope.at(
  x: Float,
  y: Float,
): Offset = Offset(size.width * x, size.height * y)

private fun DrawScope.across(
  left: Float,
  top: Float,
  right: Float,
  bottom: Float,
): Size = Size(size.width * (right - left), size.height * (bottom - top))

/** A home video as a small framed picture, as wide as [modifier] makes it. */
@Composable
internal fun VideoPictureFrame(
  picture: VideoPicture,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  val shape = Theme.shapes.xs
  Box(
    modifier
      .aspectRatio(SceneAspectRatio)
      .clip(shape)
      .border(Theme.borders.regular, colors.outline, shape)
      .drawBehind { with(picture) { draw(colors) } },
  )
}

@Preview
@Composable
private fun VideoPicturesPreview() {
  Theme(Ground.Takeover) {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Column {
        VideoPicture.entries.forEach { VideoPictureFrame(it, Modifier.width(160.dp).padding(Theme.spacing.xs)) }
      }
    }
  }
}
