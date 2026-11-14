package com.pocketvcr.feature.intro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.ui.theme.Theme

private const val SelectedWidths = 2.5f

/** One mark for each card: a ring for the others and a filled pill for the card that is showing. */
@Composable
internal fun PageDots(
  count: Int,
  selected: Int,
  color: Color,
  modifier: Modifier = Modifier,
) {
  val shape = Theme.shapes.pill
  val dot = Theme.spacing.sm
  Row(
    modifier = modifier.clearAndSetSemantics {},
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(count) { index ->
      if (index == selected) {
        Box(Modifier.size(width = dot * SelectedWidths, height = dot).background(color, shape))
      } else {
        Box(Modifier.size(dot).border(Theme.borders.regular, color, shape))
      }
    }
  }
}

private class SelectedDotProvider : PreviewParameterProvider<Int> {
  override val values = sequenceOf(0, 1, 2)
}

@Preview
@Composable
private fun PageDotsPreview(
  @PreviewParameter(SelectedDotProvider::class) selected: Int,
) {
  Theme {
    PageDots(
      count = 3,
      selected = selected,
      color = Theme.colors.content,
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md),
    )
  }
}
