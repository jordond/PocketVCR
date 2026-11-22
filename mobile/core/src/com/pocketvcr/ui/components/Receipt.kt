package com.pocketvcr.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import kotlin.math.roundToInt

/** The bars of the barcode on a 70 unit width: where each starts and how wide it is. */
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
 * A till receipt: white paper in an ink outline, torn off in a zigzag along its foot, with
 * its [content] in a column. Its hard shadow is the same shape drawn again, so it follows the
 * zigzag. What is printed on it takes the paper colours. Leave [Theme.elevation].md past its
 * right edge and under it for the shadow.
 */
@Composable
fun Receipt(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val tooth = Theme.sizes.receiptTooth
  val head = Theme.shapes.xs.squared(top = false)
  val shape = remember(tooth, head) { ReceiptShape(tooth, head) }
  CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
    Surface(modifier, shape = shape, elevation = Theme.elevation.md) {
      Column(
        Modifier.padding(Theme.spacing.md).padding(bottom = tooth.height),
        content = content,
      )
    }
  }
}

/** A rule across a receipt, in dashes. It says nothing. */
@Composable
fun ReceiptRule(modifier: Modifier = Modifier) {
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

/** A barcode in ink, as printed at the foot of a receipt. It is decoration and says nothing. */
@Composable
fun Barcode(modifier: Modifier = Modifier) {
  val color = Theme.colors.content
  Canvas(modifier.size(Theme.sizes.barcode).clearAndSetSemantics {}) {
    val unit = size.width / BarsWidth
    Bars.forEach { (start, width) ->
      drawRect(color, topLeft = Offset(start * unit, 0f), size = Size(width * unit, size.height))
    }
  }
}

/**
 * [head]'s outline down to the last [tooth]'s height of the paper, and under it a row of teeth as
 * near to [tooth]'s width as lets a whole number of them cross the paper.
 */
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

@Preview(widthDp = 390)
@Composable
private fun ReceiptPreview() {
  Theme {
    Ground(Ground.Till) {
      Receipt(Modifier.padding(Theme.spacing.xl).fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
          Text("PocketVCR", Modifier.align(Alignment.CenterHorizontally), style = Theme.typography.cardTitle)
          ReceiptRule()
          Text("Every deck", style = Theme.typography.body)
          Text("Every format", style = Theme.typography.body)
          ReceiptRule()
          Barcode(Modifier.align(Alignment.CenterHorizontally))
        }
      }
    }
  }
}
