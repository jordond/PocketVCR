package com.pocketvcr.feature.intro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.intro.ui.IntroCard
import com.pocketvcr.feature.intro.ui.IntroGroundBox
import org.jetbrains.compose.resources.stringResource

private const val TickerLoop = 3500

/**
 * Decoration, silent to a screen reader.
 */
@Composable
internal fun IntroTicker(
  text: String,
  band: Color,
  color: Color,
  modifier: Modifier = Modifier,
) {
  val measurer = rememberTextMeasurer()
  val style = Theme.typography.buttonSmall
  val line = remember(measurer, text, style) { measurer.measure(text, style, softWrap = false, maxLines = 1) }
  val gap = Theme.spacing.sm
  val phase = rememberIntroLoop(TickerLoop, label = "IntroTicker")
  val height = with(LocalDensity.current) { line.size.height.toDp() } + Theme.spacing.xs * 2

  Spacer(
    modifier
      .fillMaxWidth()
      .height(height)
      .background(band)
      .clipToBounds()
      .clearAndSetSemantics {}
      .drawBehind {
        val stride = line.size.width + gap.toPx()
        val top = (size.height - line.size.height) / 2f
        var left = -phase.value * stride
        while (left < size.width) {
          drawText(line, color = color, topLeft = Offset(left, top))
          left += stride
        }
      },
  )
}

private class IntroTickerProvider : PreviewParameterProvider<IntroCard> {
  override val values = IntroCard.entries.asSequence()
}

@Composable
private fun CardTicker(card: IntroCard) {
  PreviewTheme(fillWindow = false) {
    IntroGroundBox(card.ground, Modifier) {
      val look = card.look()
      IntroTicker(stringResource(card.ticker), band = look.tickerBand, color = look.tickerText)
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun IntroTickerPreview(
  @PreviewParameter(IntroTickerProvider::class) card: IntroCard,
) {
  CardTicker(card)
}

@LargeTextPreview
@Composable
private fun IntroTickerLargeTextPreview() {
  CardTicker(IntroCard.PickVideo)
}
