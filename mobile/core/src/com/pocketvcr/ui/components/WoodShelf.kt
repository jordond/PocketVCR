package com.pocketvcr.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors

/** Where the two grain lines of a plank are, as shares of its width, from the left and how long. */
private val PlankGrain =
  listOf(
    listOf(0.09f to 0.27f, 0.51f to 0.36f),
    listOf(0.18f to 0.33f, 0.66f to 0.21f),
  )
private const val GrainTopInPlank = 0.33f
private const val GrainLowInPlank = 0.55f

/**
 * The measures of the wooden case of the shelf's Shelf view, in pixels: an ink outline
 * round a wooden frame, and inside it a back panel with its own outline, cut into compartments by
 * planks. Its spines stand on the planks.
 */
@Immutable
internal data class WoodCase(
  val outline: Float,
  val frame: Float,
  val inset: Float,
  val spine: Float,
  val gap: Float,
) {
  /** How far the back panel's inside is from the case's outer edge, on each side. */
  val side: Float
    get() = outline * 2f + frame

  /** How many spines stand in a row of a case [width] wide: as many as fit, and one at least. */
  fun spinesPerRow(width: Float): Int {
    val inside = width - 2f * (side + inset)
    return ((inside + gap) / (spine + gap)).toInt().coerceAtLeast(1)
  }
}

@Composable
internal fun rememberWoodCase(): WoodCase {
  val density = LocalDensity.current
  val outline = Theme.borders.regular
  val frame = Theme.sizes.caseFrame
  val inset = Theme.spacing.xxs + Theme.borders.thin
  val spine = Theme.sizes.spine.width
  val gap = Theme.sizes.spineGap
  return remember(density, outline, frame, inset, spine, gap) {
    with(density) { WoodCase(outline.toPx(), frame.toPx(), inset.toPx(), spine.toPx(), gap.toPx()) }
  }
}

/** Which part of the case one item of the shelf's list is, so the case is seamless as it scrolls. */
enum class CasePart { Top, Compartment, Bottom }

/**
 * One horizontal slice of the wooden case, as wide as it is given: its [part] of the frame
 * and, for a compartment, the [content] standing on its plank. A compartment with [plank] has one
 * under it; the lowest stands on the frame. [row] varies the plank's grain. The case's shadow is
 * drawn past its right and bottom edges, so leave room for [Theme.elevation].md there.
 */
@Composable
fun WoodShelfSlice(
  part: CasePart,
  modifier: Modifier = Modifier,
  plank: Boolean = true,
  row: Int = 0,
  content: @Composable RowScope.() -> Unit = {},
) {
  val outline = Theme.colors.outline
  val shadow = Theme.colors.shadow
  val border = Theme.borders.regular
  val frame = Theme.sizes.caseFrame
  val elevation = Theme.elevation.md
  val side = border * 2 + frame
  val inset = Theme.spacing.xxs + Theme.borders.thin
  val shade = Theme.sizes.caseShade
  val decoration =
    Modifier.drawBehind {
      drawCaseSides(part, outline, shadow, border.toPx(), frame.toPx(), elevation.toPx())
    }
  when (part) {
    CasePart.Top, CasePart.Bottom -> {
      Box(
        modifier
          .fillMaxWidth()
          .height(side)
          .clearAndSetSemantics {}
          .then(decoration),
      )
    }
    CasePart.Compartment -> {
      Column(modifier.fillMaxWidth().then(decoration)) {
        Box(
          Modifier
            .fillMaxWidth()
            .padding(horizontal = side)
            .height(Theme.sizes.caseCompartment)
            .drawBehind {
              drawRect(HardwareColors.woodBack)
              drawRect(HardwareColors.woodShade, size = Size(size.width, shade.toPx()))
            },
        ) {
          Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = inset),
            horizontalArrangement = Arrangement.spacedBy(Theme.sizes.spineGap),
            verticalAlignment = Alignment.Bottom,
            content = content,
          )
        }
        if (plank) Plank(row, Modifier.padding(horizontal = side))
      }
    }
  }
}

/** A plank between two ink rules, with two short lines of grain on it. */
@Composable
private fun Plank(
  row: Int,
  modifier: Modifier = Modifier,
) {
  val outline = Theme.colors.outline
  val rule = Theme.borders.regular
  val grain = Theme.borders.thin
  Box(
    modifier
      .fillMaxWidth()
      .height(Theme.sizes.casePlank + rule * 2)
      .clearAndSetSemantics {}
      .drawBehind {
        val ruleHeight = rule.toPx()
        drawRect(HardwareColors.wood)
        drawRect(outline, size = Size(size.width, ruleHeight))
        drawRect(outline, topLeft = Offset(0f, size.height - ruleHeight), size = Size(size.width, ruleHeight))
        val inside = size.height - 2f * ruleHeight
        PlankGrain[row % PlankGrain.size].forEachIndexed { index, (start, length) ->
          val y = ruleHeight + inside * (if (index == 0) GrainTopInPlank else GrainLowInPlank)
          drawRect(
            HardwareColors.woodGrain,
            topLeft = Offset(size.width * start, y),
            size = Size(size.width * length, grain.toPx()),
          )
        }
      },
  )
}

/**
 * The frame either side of the back panel, from the outside in: an ink outline, the wood, and the
 * panel's own outline, with the case's ink shadow to the right. The top and the bottom also draw
 * the frame across, and the bottom the shadow under it.
 */
private fun DrawScope.drawCaseSides(
  part: CasePart,
  outline: Color,
  shadow: Color,
  border: Float,
  frame: Float,
  elevation: Float,
) {
  val width = size.width
  val height = size.height
  val shadowTop = if (part == CasePart.Top) elevation else 0f
  drawRect(shadow, topLeft = Offset(width, shadowTop), size = Size(elevation, height - shadowTop))
  if (part == CasePart.Bottom) {
    drawRect(shadow, topLeft = Offset(elevation, height), size = Size(width, elevation))
  }
  val side = border * 2f + frame
  when (part) {
    CasePart.Compartment -> {
      listOf(0f, width - side).forEach { left ->
        drawRect(HardwareColors.wood, topLeft = Offset(left, 0f), size = Size(side, height))
        drawRect(outline, topLeft = Offset(left, 0f), size = Size(border, height))
        drawRect(outline, topLeft = Offset(left + side - border, 0f), size = Size(border, height))
      }
    }
    CasePart.Top, CasePart.Bottom -> {
      drawRect(HardwareColors.wood)
      val outer = if (part == CasePart.Top) 0f else height - border
      val inner = if (part == CasePart.Top) height - border else 0f
      drawRect(outline, topLeft = Offset(0f, outer), size = Size(width, border))
      drawRect(outline, topLeft = Offset(0f, 0f), size = Size(border, height))
      drawRect(outline, topLeft = Offset(width - border, 0f), size = Size(border, height))
      drawRect(outline, topLeft = Offset(side - border, inner), size = Size(width - 2f * (side - border), border))
    }
  }
}

@Preview(widthDp = 390)
@Composable
private fun WoodShelfPreview() {
  Theme {
    Column(Modifier.drawBehind { drawRect(Ground.Aisle.colors.ground) }.padding(Theme.spacing.sm)) {
      WoodShelfSlice(CasePart.Top)
      WoodShelfSlice(CasePart.Compartment, row = 0) {
        SleeveColor.entries.forEachIndexed { index, color ->
          TapeSpine(
            name = "Tape $index",
            duration = "12m",
            sleeveColor = color,
            onClick = {},
            modifier = Modifier.width(Theme.sizes.spine.width),
          )
        }
      }
      WoodShelfSlice(CasePart.Compartment, plank = false, row = 1)
      WoodShelfSlice(CasePart.Bottom)
    }
  }
}
