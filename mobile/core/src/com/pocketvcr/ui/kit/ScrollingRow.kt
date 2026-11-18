package com.pocketvcr.ui.kit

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
import androidx.compose.ui.unit.Dp
import com.pocketvcr.ui.theme.Theme

/**
 * A row that scrolls sideways and runs edge to edge through its parent's [gutter], with the gutter
 * inside the scroll so the first item lines up with the text above it. [itemRoom] keeps rings and
 * shadows that reach past an item from being cut at the top and bottom.
 */
@Composable
fun ScrollingRow(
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

@Preview
@Composable
private fun ScrollingRowPreview() {
  Theme {
    Column(
      Modifier.background(Theme.colors.ground).padding(horizontal = Theme.spacing.screenSide),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      Text("Swatches", style = Theme.typography.caption)
      ScrollingRow {
        repeat(PreviewItems) {
          Box(Modifier.size(Theme.sizes.touchTarget).background(Theme.colors.highlight, Theme.shapes.circle))
        }
      }
    }
  }
}

private const val PreviewItems = 12
