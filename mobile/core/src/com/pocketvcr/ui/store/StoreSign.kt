package com.pocketvcr.ui.store

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.kit.text.FittedText
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.offsetShadow
import kotlin.math.roundToInt

private const val TitleLines = 2
private const val FewestBulbs = 2
private const val FewestScallops = 3

private const val ScallopRound = 0.6f

/**
 * Leave `Theme.elevation.md` past its right edge and under it for the shadow.
 */
@Composable
internal fun StoreSign(
  title: String,
  modifier: Modifier = Modifier,
) {
  val night = Ground.Night.colors
  val shape = Theme.shapes.sm
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .offsetShadow(Theme.elevation.md, shape, Theme.colors.primary)
        .clip(shape)
        .background(night.ground)
        .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.sm),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Bulbs(night.highlight)
    FittedText(
      text = title,
      modifier = Modifier.fillMaxWidth().semantics { heading() },
      color = night.content,
      style = Theme.typography.screenTitle,
      maxLines = TitleLines,
    )
    Bulbs(night.highlight)
  }
}

@Composable
private fun Bulbs(color: Color) {
  val bulb = Theme.sizes.signBulb
  val gap = Theme.sizes.signBulbGap
  Canvas(Modifier.fillMaxWidth().height(bulb).clearAndSetSemantics {}) {
    val diameter = bulb.toPx()
    val count = ((size.width + gap.toPx()) / (diameter + gap.toPx())).toInt().coerceAtLeast(FewestBulbs)
    val step = (size.width - diameter) / (count - 1)
    repeat(count) { index ->
      drawCircle(color, diameter / 2f, Offset(diameter / 2f + index * step, size.height / 2f))
    }
  }
}

@Composable
internal fun StoreAwning(modifier: Modifier = Modifier) {
  val stripe = Theme.colors.secondary
  val paper = Theme.colors.surface
  val outline = Theme.colors.outline
  val line = Theme.borders.regular
  val band = Theme.sizes.awningBand
  val drop = Theme.sizes.awningDrop
  val aim = Theme.sizes.awningScallop
  Canvas(modifier.fillMaxWidth().height(band + drop - line).clearAndSetSemantics {}) {
    val stroke = line.toPx()
    val bandHeight = band.toPx()
    val dropHeight = drop.toPx()
    val wanted = (size.width / aim.toPx()).roundToInt().coerceAtLeast(FewestScallops)
    val count = if (wanted % 2 == 0) wanted + 1 else wanted
    // Neighbours share an outline, so each scallop is a line wider than its share.
    val width = (size.width + (count - 1) * stroke) / count
    val top = bandHeight - stroke
    val round = dropHeight * ScallopRound
    repeat(count) { index ->
      val left = index * (width - stroke)
      val scallop = scallopPath(left + stroke / 2f, top + stroke / 2f, width - stroke, dropHeight - stroke, round)
      drawPath(scallop, if (index % 2 == 0) paper else stripe)
      drawPath(scallop, outline, style = Stroke(stroke))
    }
    drawRect(stripe, size = Size(size.width, bandHeight))
    drawRect(
      outline,
      topLeft = Offset(stroke / 2f, stroke / 2f),
      size = Size(size.width - stroke, bandHeight - stroke),
      style = Stroke(stroke),
    )
  }
}

private fun scallopPath(
  left: Float,
  top: Float,
  width: Float,
  height: Float,
  round: Float,
): Path {
  val radius = round.coerceAtMost(width / 2f)
  val right = left + width
  val bottom = top + height
  return Path().apply {
    moveTo(left, top)
    lineTo(right, top)
    lineTo(right, bottom - radius)
    quadraticTo(right, bottom, right - radius, bottom)
    lineTo(left + radius, bottom)
    quadraticTo(left, bottom, left, bottom - radius)
    close()
  }
}

@Composable
private fun StoreSignSample() {
  Column(
    Modifier.padding(Theme.spacing.lg).padding(end = Theme.elevation.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
  ) {
    StoreSign("The store")
    StoreAwning()
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Preview(widthDp = PreviewSizes.ExpandedWidth)
@Composable
private fun StoreSignPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { StoreSignSample() }
}

@LargeTextPreview
@Preview(
  name = "Large text, small phone",
  widthDp = PreviewSizes.PhoneSmallWidth,
  fontScale = PreviewSizes.LargeFontScale,
)
@Composable
private fun StoreSignLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fontScale = PreviewSizes.LargeFontScale, fillWindow = false) { StoreSignSample() }
}
