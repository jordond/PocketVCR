package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.FittedText
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors

/**
 * A card on a colour ground, striped like a tape sleeve: a band in the sleeve colour that holds
 * the heading, the sleeve's thin accent line under it, then the content.
 */
@Composable
fun BandedCard(
  heading: String,
  color: SleeveColor,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  trailing: String? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  // The card is white, so what is in it takes the paper colours, whose muted text reads on white.
  CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
    Surface(modifier.fillMaxWidth(), elevation = Theme.elevation.md) {
      Column {
        BandTop(heading, color, icon, trailing, Theme.sizes.groupBand)
        Separator(thickness = Theme.borders.regular)
        content()
      }
    }
  }
}

/** The top of a [BandedCard] standing alone, as the heading of what follows it on the ground. */
@Composable
fun Band(
  heading: String,
  color: SleeveColor,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  trailing: String? = null,
) {
  CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
    Surface(modifier.fillMaxWidth(), shape = Theme.shapes.xs, elevation = Theme.elevation.sm) {
      Column {
        BandTop(heading, color, icon, trailing, Theme.sizes.band)
      }
    }
  }
}

@Composable
private fun BandTop(
  heading: String,
  color: SleeveColor,
  icon: ImageVector?,
  trailing: String?,
  height: Dp,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(height)
        .background(color.fill)
        .padding(horizontal = Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) Icon(icon, tint = color.content, size = Theme.sizes.iconSmall)
    // The band is a fixed height, so a heading too long for its one line shrinks to stay whole.
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
      FittedText(
        text = heading,
        modifier = Modifier.semantics { heading() },
        color = color.content,
        style = Theme.typography.cardTitle,
        textAlign = TextAlign.Start,
        maxLines = 1,
      )
    }
    if (trailing != null) {
      Text(trailing, color = color.content, style = Theme.typography.caption, maxLines = 1)
    }
  }
  Separator(color = color.stripeAccent, thickness = Theme.sizes.groupAccent)
}

private class BandColorProvider : PreviewParameterProvider<SleeveColor> {
  override val values = SleeveColor.entries.asSequence()
}

@Preview
@Composable
private fun BandedCardPreview(
  @PreviewParameter(BandColorProvider::class) color: SleeveColor,
) {
  Theme {
    Ground(Ground.Counter) {
      Column(
        modifier = Modifier.padding(Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        BandedCard("The deck", color, icon = Icons.Deck) {
          Text("A row", Modifier.padding(Theme.spacing.md))
        }
        Band("March 2024", color, trailing = "12 videos")
      }
    }
  }
}
