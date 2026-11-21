package com.pocketvcr.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.Ground as GroundKind

private const val PriceTilt = 3f

/** What a thing costs: the highlight tag, tilted like a sticker on it. On a thing in the highlight it takes [color]. */
@Composable
fun PriceTag(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = Theme.colors.highlight,
) {
  Tag(
    text = text,
    modifier = modifier,
    color = color,
    tiltDegrees = PriceTilt,
    outline = Theme.colors.shadow,
  )
}

/** Where a thing stands for this customer, such as Yours or In use: the surface tag, flat. */
@Composable
fun StandingTag(
  text: String,
  modifier: Modifier = Modifier,
) {
  Tag(
    text = text,
    modifier = modifier,
    color = Theme.colors.surface,
    outline = Theme.colors.shadow,
  )
}

@Preview
@Composable
private fun StoreTagsPreview() {
  Theme {
    Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
      GroundKind.entries.forEach { ground ->
        Ground(ground) {
          Row(
            Modifier.padding(Theme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
          ) {
            PriceTag("USD 4.99")
            StandingTag("Yours")
          }
        }
      }
    }
  }
}
