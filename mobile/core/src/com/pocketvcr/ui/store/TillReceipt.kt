package com.pocketvcr.ui.store

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.ui.hardware.squared
import kotlin.math.roundToInt

// On a 70 unit width: where each starts and how wide it is.
private val Bars =
  listOf(
    0f to 3f,
    5f to 1f,
    8f to 2f,
    12f to 4f,
    18f to 1f,
    21f to 3f,
    26f to 2f,
    30f to 1f,
    33f to 4f,
    39f to 2f,
    43f to 1f,
    46f to 3f,
    51f to 2f,
    55f to 4f,
    61f to 1f,
    64f to 3f,
    68f to 2f,
  )
private const val BarsWidth = 70f

/**
 * Draws its shadow as the same zigzag shape again. Leave `Theme.elevation.md` past its right edge and under it for the
 * shadow.
 */
@Composable
internal fun TillReceipt(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val tooth = Theme.sizes.receiptTooth
  val head = Theme.shapes.xs.squared(top = false)
  val shape = remember(tooth, head) { ReceiptShape(tooth, head) }
  ProvideGround(Ground.Paper) {
    Surface(modifier, shape = shape, elevation = Theme.elevation.md) {
      Column(
        Modifier.padding(Theme.spacing.md).padding(bottom = tooth.height),
        content = content,
      )
    }
  }
}

@Composable
internal fun ReceiptRule(modifier: Modifier = Modifier) {
  val color = Theme.colors.outline
  val line = Theme.borders.thin
  val dash = Theme.sizes.dashLength
  val gap = Theme.sizes.dashGap
  Canvas(modifier.fillMaxWidth().height(line).clearAndSetSemantics {}) {
    drawLine(
      color = color,
      start = Offset(0f, size.height / 2f),
      end = Offset(size.width, size.height / 2f),
      strokeWidth = line.toPx(),
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx())),
    )
  }
}

@Composable
internal fun ReceiptBarcode(modifier: Modifier = Modifier) {
  val color = Theme.colors.content
  Canvas(modifier.size(Theme.sizes.barcode).clearAndSetSemantics {}) {
    val unit = size.width / BarsWidth
    Bars.forEach { (start, width) ->
      drawRect(color, topLeft = Offset(start * unit, 0f), size = Size(width * unit, size.height))
    }
  }
}

// Sizes the teeth as near to tooth's width as lets a whole number of them cross the paper.
private class ReceiptShape(
  private val tooth: DpSize,
  private val head: Shape,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val drop = with(density) { tooth.height.toPx() }.coerceAtMost(size.height)
    val count = (size.width / with(density) { tooth.width.toPx() }).roundToInt().coerceAtLeast(1)
    val width = size.width / count
    val foot = size.height - drop
    val paper = Path().apply { addOutline(head.createOutline(Size(size.width, foot), layoutDirection, density)) }
    val teeth =
      Path().apply {
        moveTo(0f, foot)
        repeat(count) { index ->
          lineTo(index * width + width / 2f, size.height)
          lineTo((index + 1) * width, foot)
        }
        close()
      }
    return Outline.Generic(Path.combine(PathOperation.Union, paper, teeth))
  }
}

@Composable
private fun TillReceiptSample() {
  TillReceipt(Modifier.padding(Theme.spacing.xl).fillMaxWidth()) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      Text("PocketVCR", Modifier.align(Alignment.CenterHorizontally), style = Theme.typography.cardTitle)
      ReceiptRule()
      Text("Every deck", style = Theme.typography.body)
      Text("Every format", style = Theme.typography.body)
      ReceiptRule()
      ReceiptBarcode(Modifier.align(Alignment.CenterHorizontally))
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TillReceiptPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { TillReceiptSample() }
}

@LargeTextPreview
@Composable
private fun TillReceiptLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { TillReceiptSample() }
}
