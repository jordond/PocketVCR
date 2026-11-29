package com.pocketvcr.ui.store

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors

// The width of one repeat of the pattern. Its height follows the repeat's.
private const val RepeatGrid = 78f
private const val ConfettiTilt = -30f

/**
 * Lays [content] out on the night colours, one under another where the controls do not fit side by side. Given the
 * screen's full width, the carpet reaches both edges and under the bottom system bar, and keeps its content clear of
 * the bars and cutouts on those three sides.
 */
@Composable
internal fun StoreCarpet(
  modifier: Modifier = Modifier,
  minHeight: Dp = Theme.sizes.carpetMin,
  content: @Composable FlowRowScope.() -> Unit,
) {
  val repeat = Theme.sizes.carpetRepeat
  Column(modifier.fillMaxWidth()) {
    Separator(thickness = Theme.borders.regular)
    Box(
      Modifier
        .fillMaxWidth()
        .height(Theme.sizes.baseboard)
        .background(Ground.Paper.colors.ground)
        .clearAndSetSemantics {},
    )
    Separator(thickness = Theme.borders.regular)
    GroundSurface(Ground.Night, Modifier.fillMaxWidth()) {
      // At a large text size, what does not fit beside the first control goes under it.
      FlowRow(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .drawWithCache {
              val across = repeat.width.toPx()
              val down = repeat.height.toPx()
              val unit = across / RepeatGrid
              val squiggle =
                Path().apply {
                  moveTo(6f * unit, 16f * unit)
                  relativeQuadraticTo(6f * unit, -9f * unit, 12f * unit, 0f)
                  relativeQuadraticTo(6f * unit, 9f * unit, 12f * unit, 0f)
                }
              val triangle =
                Path().apply {
                  moveTo(52f * unit, 8f * unit)
                  lineTo(61f * unit, 23f * unit)
                  lineTo(43f * unit, 23f * unit)
                  close()
                }
              onDrawBehind {
                clipRect {
                  var top = 0f
                  while (top < size.height) {
                    var left = 0f
                    while (left < size.width) {
                      translate(left, top) {
                        drawPath(squiggle, Palette.tealLight, style = Stroke(4f * unit))
                        drawPath(triangle, Palette.yellow)
                        drawCircle(Palette.magentaLight, 6f * unit, Offset(20f * unit, 46f * unit))
                        rotate(ConfettiTilt, pivot = Offset(56f * unit, 44.5f * unit)) {
                          drawRect(Palette.paper, Offset(46f * unit, 42f * unit), Size(20f * unit, 5f * unit))
                        }
                      }
                      left += across
                    }
                    top += down
                  }
                }
              }
            }.safePadding(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
            .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically,
        content = content,
      )
    }
  }
}

@Composable
private fun StoreCarpetSample() {
  StoreCarpet(Modifier.padding(top = Theme.spacing.xl)) {
    Button(
      onClick = {},
      variant = ButtonVariant.Outline,
      size = ButtonSize.Small,
      elevation = Theme.elevation.sm,
    ) {
      Text("Restore purchases")
    }
    Sticker("Be kind, rewind", elevation = Theme.elevation.sm)
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Preview(widthDp = PreviewSizes.ExpandedWidth)
@Composable
private fun StoreCarpetPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { StoreCarpetSample() }
}

@LargeTextPreview
@Composable
private fun StoreCarpetLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { StoreCarpetSample() }
}
