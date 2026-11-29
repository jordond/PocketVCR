package com.pocketvcr.ui.hardware.television

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.HardwareColors

private const val DiagonalToBandRatio = 0.7071f

/**
 * Reads [progress], from 0 to 1 or null to draw nothing, while drawing. Outlined in the on-screen display's white,
 * since it belongs to the picture. Give it a width with [modifier].
 */
@Composable
internal fun TubeLoadingBar(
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

private class PreviewTubeLoadingBar(
  val progress: Float,
)

private class TubeLoadingBarProvider : PreviewParameterProvider<PreviewTubeLoadingBar> {
  override val values = sequenceOf(0f, 0.4f, 1f).map(::PreviewTubeLoadingBar)
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun TubeLoadingBarPreview(
  @PreviewParameter(TubeLoadingBarProvider::class) bar: PreviewTubeLoadingBar,
) {
  PreviewTheme(fillWindow = false) {
    Box(
      Modifier.fillMaxWidth().aspectRatio(ScreenAspectRatio),
      contentAlignment = Alignment.Center,
    ) {
      BlueScreen(Modifier.matchParentSize())
      TubeLoadingBar(progress = { bar.progress }, modifier = Modifier.fillMaxWidth())
    }
  }
}
