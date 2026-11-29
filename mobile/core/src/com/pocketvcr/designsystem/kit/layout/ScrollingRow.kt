package com.pocketvcr.designsystem.kit.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

/**
 * Runs edge to edge through its parent's [gutter], with the gutter inside the scroll so the first item
 * lines up with the text above. [itemRoom] keeps rings and shadows that reach past an item from being cut.
 */
@Composable
internal fun ScrollingRow(
  modifier: Modifier = Modifier,
  gutter: Dp = Theme.spacing.screenSide,
  itemRoom: Dp = Theme.spacing.xxs,
  horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(Theme.spacing.xs),
  verticalAlignment: Alignment.Vertical = Alignment.Top,
  content: @Composable RowScope.() -> Unit,
) {
  Row(
    modifier =
      modifier
        .bleed(horizontal = gutter)
        .horizontalScroll(rememberScrollState())
        .padding(PaddingValues(horizontal = gutter, vertical = itemRoom)),
    horizontalArrangement = horizontalArrangement,
    verticalAlignment = verticalAlignment,
    content = content,
  )
}

private class ScrollingRowGroundProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Paper, Ground.Night, Ground.Counter)
}

@Preview
@Composable
private fun ScrollingRowPreview(
  @PreviewParameter(ScrollingRowGroundProvider::class) ground: Ground,
) {
  PreviewTheme(ground, fillWindow = false) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      Text("Swatches", style = Theme.typography.caption)
      ScrollingRow(gutter = Theme.spacing.md) {
        repeat(12) {
          Box(Modifier.size(Theme.sizes.touchTarget).background(Theme.colors.highlight, Theme.shapes.circle))
        }
      }
    }
  }
}
