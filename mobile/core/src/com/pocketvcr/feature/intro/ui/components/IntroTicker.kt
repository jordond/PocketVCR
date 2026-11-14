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
import com.pocketvcr.ui.theme.Theme

/** How long one copy of the words takes to pass a point. */
private const val TickerLoop = 3500

/**
 * A band across the card in which [text] runs end to end, over and over, towards the left. It is
 * decoration and says nothing to a screen reader.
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

@Preview(widthDp = 390)
@Composable
private fun IntroTickerPreview() {
  Theme {
    IntroTicker(text = "Be kind // Rewind //", band = Theme.colors.outline, color = Theme.colors.highlight)
  }
}
