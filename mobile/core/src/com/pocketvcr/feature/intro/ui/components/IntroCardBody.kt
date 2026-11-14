package com.pocketvcr.feature.intro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme

/**
 * The illustration and the words of one card. Upright, the illustration takes the room the words
 * leave and shrinks first, down to a minimum, and below that the whole body scrolls. Wide, the
 * illustration sits beside the words and the words scroll.
 */
@Composable
internal fun IntroCardBody(
  landscape: Boolean,
  illustration: @Composable () -> Unit,
  words: @Composable ColumnScope.() -> Unit,
  modifier: Modifier = Modifier,
) {
  if (landscape) {
    Row(
      modifier = modifier.fillMaxSize(),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(Modifier.weight(1f).fillMaxHeight()) { illustration() }
      Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        content = words,
      )
    }
  } else {
    BoxWithConstraints(modifier.fillMaxSize()) {
      val viewportHeight = maxHeight
      Box(Modifier.verticalScroll(rememberScrollState())) {
        IllustrationAboveWords(
          viewportHeight = viewportHeight,
          illustration = illustration,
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
}

@Composable
private fun IllustrationAboveWords(
  viewportHeight: Dp,
  illustration: @Composable () -> Unit,
  words: @Composable () -> Unit,
) {
  val gap = Theme.spacing.md
  val minimum = Theme.sizes.illustrationMin
  Layout(
    content = {
      Box { illustration() }
      words()
    },
  ) { measurables, constraints ->
    val gapPx = gap.roundToPx()
    val wordsPlaced =
      measurables[1].measure(
        constraints.copy(minWidth = constraints.maxWidth, minHeight = 0, maxHeight = Constraints.Infinity),
      )
    val illustrationHeight =
      (viewportHeight.roundToPx() - wordsPlaced.height - gapPx).coerceAtLeast(minimum.roundToPx())
    val illustrationPlaced = measurables[0].measure(Constraints.fixed(constraints.maxWidth, illustrationHeight))
    layout(constraints.maxWidth, illustrationHeight + gapPx + wordsPlaced.height) {
      illustrationPlaced.place(0, 0)
      wordsPlaced.place(0, illustrationHeight + gapPx)
    }
  }
}

private class LandscapeProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(false, true)
}

@Preview(widthDp = 480)
@Composable
private fun IntroCardBodyPreview(
  @PreviewParameter(LandscapeProvider::class) landscape: Boolean,
) {
  Theme {
    IntroCardBody(
      landscape = landscape,
      illustration = { HomeVideoScene(Modifier.fillMaxSize(), framed = false) },
      words = {
        Text("Pick a video", style = Theme.typography.display)
        Text("Any video on your phone can be a tape.", style = Theme.typography.bodyLarge)
      },
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md).height(360.dp),
    )
  }
}
