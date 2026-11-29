package com.pocketvcr.designsystem.kit.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.composeunstyled.Indicator
import com.composeunstyled.UnstyledProgress
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.motion.rememberLoopPhase
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme

private const val FullTurnDegrees = 360f
private const val SpinnerSweepDegrees = 270f
private const val SpinnerFrozenPhase = 0.125f
private const val DiagonalToBandRatio = 0.7071f

@Composable
internal fun ProgressBar(
  progress: Float,
  modifier: Modifier = Modifier,
  contentDescription: String? = null,
  stripeColor: Color = Theme.colors.primary,
  stripeAlternateColor: Color = Theme.colors.highlight,
  thin: Boolean = false,
) {
  val shape = Theme.shapes.pill
  val phase = rememberLoopPhase(durationMillis = Motion.StripeLoop, label = "ProgressStripes")

  UnstyledProgress(
    progress = progress.coerceIn(0f, 1f),
    modifier =
      modifier
        .fillMaxWidth()
        .height(if (thin) Theme.sizes.progressBarThin else Theme.sizes.progressBar)
        .describedBy(contentDescription),
  ) {
    Box(Modifier.fillMaxSize().clip(shape).background(Theme.colors.surface)) {
      Indicator(
        Modifier
          .clipToBounds()
          .movingStripes(
            phase = phase,
            band = Theme.sizes.progressStripe,
            color = stripeColor,
            alternateColor = stripeAlternateColor,
          ),
      )
      OutlineOverlay(shape)
    }
  }
}

@Composable
internal fun Spinner(
  modifier: Modifier = Modifier,
  color: Color = Color.Unspecified,
  size: Dp = Theme.sizes.spinner,
  contentDescription: String? = null,
) {
  val phase =
    rememberLoopPhase(
      durationMillis = Motion.SpinLoop,
      label = "Spinner",
      frozenPhase = SpinnerFrozenPhase,
    )
  val arcColor = color.takeOrElse { LocalContentColor.current }
  val strokeWidth = Theme.borders.regular

  UnstyledProgress(modifier = modifier.size(size).describedBy(contentDescription)) {
    Box(
      Modifier.fillMaxSize().drawBehind {
        val stroke = strokeWidth.toPx()
        drawArc(
          color = arcColor,
          startAngle = phase.value * FullTurnDegrees,
          sweepAngle = SpinnerSweepDegrees,
          useCenter = false,
          topLeft = Offset(stroke / 2, stroke / 2),
          size = Size(this.size.width - stroke, this.size.height - stroke),
          style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
      },
    )
  }
}

private fun Modifier.describedBy(contentDescription: String?): Modifier =
  if (contentDescription != null) {
    semantics { this.contentDescription = contentDescription }
  } else {
    this
  }

private fun Modifier.movingStripes(
  phase: State<Float>,
  band: Dp,
  color: Color,
  alternateColor: Color,
): Modifier =
  drawBehind {
    val bandWidth = band.toPx()
    val period = bandWidth * 2
    val height = size.height
    drawRect(color)
    var x = -height - period + phase.value * period
    while (x < size.width + bandWidth) {
      drawLine(
        color = alternateColor,
        start = Offset(x - bandWidth, height + bandWidth),
        end = Offset(x + height + bandWidth, -bandWidth),
        strokeWidth = bandWidth * DiagonalToBandRatio,
      )
      x += period
    }
  }

private class PreviewProgress(
  val progress: Float,
  val thin: Boolean = false,
  val ground: Ground = Ground.Paper,
)

private class ProgressProvider : PreviewParameterProvider<PreviewProgress> {
  override val values =
    sequenceOf(
      PreviewProgress(0f),
      PreviewProgress(0.4f),
      PreviewProgress(1f),
      PreviewProgress(0.4f, thin = true),
      PreviewProgress(0.4f, ground = Ground.Night),
      PreviewProgress(0.4f, thin = true, ground = Ground.Till),
    )
}

@Preview
@Composable
private fun ProgressBarPreview(
  @PreviewParameter(ProgressProvider::class) bar: PreviewProgress,
) {
  PreviewTheme(bar.ground, fillWindow = false) {
    ProgressBar(progress = bar.progress, thin = bar.thin)
  }
}

private class SpinnerGroundProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Paper, Ground.Night, Ground.Till)
}

@Preview
@Composable
private fun SpinnerPreview(
  @PreviewParameter(SpinnerGroundProvider::class) ground: Ground,
) {
  PreviewTheme(ground, fillWindow = false) {
    Spinner()
  }
}
