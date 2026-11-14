package com.pocketvcr.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import com.pocketvcr.ui.theme.Theme

private const val DiagonalToBandRatio = 0.7071f

/**
 * The striped bar the television shows while the deck threads a tape. [progress] is how
 * full it is, from 0 to 1, or null to draw nothing, and is read while drawing. It belongs to the
 * picture, so it is outlined in the on-screen display's white. Give it a width with [modifier].
 */
@Composable
fun TubeLoadingBar(
  progress: () -> Float?,
  modifier: Modifier = Modifier,
) {
  val stripe = Theme.colors.primary
  val alternate = Theme.colors.highlight
  val band = Theme.sizes.progressStripe
  val outline = Theme.borders.thin

  Spacer(
    modifier
      .height(Theme.sizes.progressBar)
      .drawWithCache {
        val pill = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(size.height / 2))) }
        val pitch = band.toPx() * 2
        onDrawBehind {
          val filled = progress() ?: return@onDrawBehind
          clipPath(pill) {
            clipRect(right = size.width * filled.coerceIn(0f, 1f)) {
              drawRect(stripe)
              var left = -size.height
              while (left < size.width) {
                drawLine(
                  color = alternate,
                  start = Offset(left, size.height),
                  end = Offset(left + size.height, 0f),
                  strokeWidth = band.toPx() * DiagonalToBandRatio,
                )
                left += pitch
              }
            }
          }
          drawPath(pill, HardwareColors.osd, style = Stroke(outline.toPx() * 2))
        }
      },
  )
}
