package com.pocketvcr.feature.intro.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.intro.ui.IntroCard
import org.jetbrains.compose.resources.stringResource

// Drops the band when it would leave the illustration less than this many times its minimum height.
private const val RoomForBand = 1.5f

/**
 * When room is short the band goes first, then the illustration shrinks to its minimum, then the body scrolls.
 */
@Composable
internal fun IntroCardBody(
  illustration: @Composable () -> Unit,
  band: @Composable () -> Unit,
  words: @Composable ColumnScope.() -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier.fillMaxSize()) {
    val viewportHeight = maxHeight
    Box(Modifier.verticalScroll(rememberScrollState())) {
      IllustrationAboveWords(
        viewportHeight = viewportHeight,
        illustration = illustration,
        band = band,
        words = {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
            content = words,
          )
        },
      )
    }
  }
}

@Composable
private fun IllustrationAboveWords(
  viewportHeight: Dp,
  illustration: @Composable () -> Unit,
  band: @Composable () -> Unit,
  words: @Composable () -> Unit,
) {
  val gap = Theme.spacing.md
  val minimum = Theme.sizes.illustrationMin
  Layout(
    content = {
      Box { illustration() }
      Box { band() }
      words()
    },
  ) { measurables, constraints ->
    val gapPx = gap.roundToPx()
    val loose = constraints.copy(minWidth = constraints.maxWidth, minHeight = 0, maxHeight = Constraints.Infinity)
    val bandPlaced = measurables[1].measure(loose)
    val wordsPlaced = measurables[2].measure(loose)
    val room = viewportHeight.roundToPx() - wordsPlaced.height - gapPx
    val roomBesideBand = room - bandPlaced.height - gapPx
    val banded = roomBesideBand >= (minimum * RoomForBand).roundToPx()
    val illustrationHeight = (if (banded) roomBesideBand else room).coerceAtLeast(minimum.roundToPx())
    val illustrationPlaced = measurables[0].measure(Constraints.fixed(constraints.maxWidth, illustrationHeight))
    val wordsTop = illustrationHeight + gapPx + if (banded) bandPlaced.height + gapPx else 0
    layout(constraints.maxWidth, wordsTop + wordsPlaced.height) {
      illustrationPlaced.place(0, 0)
      if (banded) bandPlaced.place(0, illustrationHeight + gapPx)
      wordsPlaced.place(0, wordsTop)
    }
  }
}

@Composable
private fun PickVideoBody() {
  PreviewTheme(Ground.Takeover) {
    val card = IntroCard.PickVideo
    val look = card.look()
    IntroCardBody(
      illustration = { PickVideoIllustration(Modifier.fillMaxSize()) },
      band = { IntroTicker(stringResource(card.ticker), band = look.tickerBand, color = look.tickerText) },
      words = {
        Text(card.title, style = Theme.typography.display)
        Text(card.sentence, style = Theme.typography.bodyLarge)
      },
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun IntroCardBodyPreview() {
  PickVideoBody()
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun IntroCardBodyShortPreview() {
  PickVideoBody()
}

@LargeTextPreview
@Composable
private fun IntroCardBodyLargeTextPreview() {
  PickVideoBody()
}
