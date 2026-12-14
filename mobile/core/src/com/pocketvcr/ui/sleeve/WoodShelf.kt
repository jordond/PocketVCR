package com.pocketvcr.ui.sleeve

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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.holiday.SnowCap
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.ui.hardware.HardwareColors

// Shares of the plank's width: from the left, and how long.
private val PlankGrain =
  listOf(
    listOf(0.09f to 0.27f, 0.51f to 0.36f),
    listOf(0.18f to 0.33f, 0.66f to 0.21f),
  )
private const val GrainTopInPlank = 0.33f
private const val GrainLowInPlank = 0.55f

/**
 * Holds the wooden case's measures in pixels.
 */
@Immutable
internal data class WoodCase(
  val outline: Float,
  val frame: Float,
  val inset: Float,
  val spine: Float,
  val gap: Float,
) {
  /**
   * Measures from the case's outer edge to the back panel's inside.
   */
  val side: Float
    get() = outline * 2f + frame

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

/**
 * Names the part of the case each item of the shelf's list draws, so the case is seamless as it scrolls.
 */
internal enum class CaseSlice { Top, Compartment, Bottom }

/**
 * Draws the case's shadow past its right and bottom edges, so leave room for `Theme.elevation.md` there. The lowest
 * compartment has no [plank]: it stands on the frame. [row] varies the plank's grain.
 */
@Composable
internal fun WoodShelfSlice(
  slice: CaseSlice,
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
      drawCaseSides(slice, outline, shadow, border.toPx(), frame.toPx(), elevation.toPx())
    }
  when (slice) {
    CaseSlice.Top, CaseSlice.Bottom -> {
      Box(
        modifier
          .fillMaxWidth()
          .height(side)
          .clearAndSetSemantics {}
          .then(decoration),
      ) {
        // Snow lies along the case's top board, not on the spines.
        if (slice == CaseSlice.Top) SnowCap(Modifier.matchParentSize())
      }
    }
    CaseSlice.Compartment -> {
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

private fun DrawScope.drawCaseSides(
  slice: CaseSlice,
  outline: Color,
  shadow: Color,
  border: Float,
  frame: Float,
  elevation: Float,
) {
  val width = size.width
  val height = size.height
  val shadowTop = if (slice == CaseSlice.Top) elevation else 0f
  drawRect(shadow, topLeft = Offset(width, shadowTop), size = Size(elevation, height - shadowTop))
  if (slice == CaseSlice.Bottom) {
    drawRect(shadow, topLeft = Offset(elevation, height), size = Size(width, elevation))
  }
  val side = border * 2f + frame
  when (slice) {
    CaseSlice.Compartment -> {
      listOf(0f, width - side).forEach { left ->
        drawRect(HardwareColors.wood, topLeft = Offset(left, 0f), size = Size(side, height))
        drawRect(outline, topLeft = Offset(left, 0f), size = Size(border, height))
        drawRect(outline, topLeft = Offset(left + side - border, 0f), size = Size(border, height))
      }
    }
    CaseSlice.Top, CaseSlice.Bottom -> {
      drawRect(HardwareColors.wood)
      val outer = if (slice == CaseSlice.Top) 0f else height - border
      val inner = if (slice == CaseSlice.Top) height - border else 0f
      drawRect(outline, topLeft = Offset(0f, outer), size = Size(width, border))
      drawRect(outline, topLeft = Offset(0f, 0f), size = Size(border, height))
      drawRect(outline, topLeft = Offset(width - border, 0f), size = Size(border, height))
      drawRect(outline, topLeft = Offset(side - border, inner), size = Size(width - 2f * (side - border), border))
    }
  }
}

private class WoodShelfHolidayProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(false, true)
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun WoodShelfSlicePreview(
  @PreviewParameter(WoodShelfHolidayProvider::class) holiday: Boolean,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false, holiday = holiday) {
    Column {
      WoodShelfSlice(CaseSlice.Top)
      WoodShelfSlice(CaseSlice.Compartment, row = 0) {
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
      WoodShelfSlice(CaseSlice.Compartment, plank = false, row = 1)
      WoodShelfSlice(CaseSlice.Bottom)
    }
  }
}
