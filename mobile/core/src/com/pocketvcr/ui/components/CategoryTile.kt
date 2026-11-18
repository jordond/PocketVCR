package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.pressIntoShadow
import com.pocketvcr.ui.kit.rememberPressProgress
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors

private const val ArtAspect = 2f

/**
 * A category of the store: a coloured panel for its [art] over its name and a count. It presses
 * into its shadow and reports a tap, and takes the width its grid gives it.
 */
@Composable
fun CategoryTile(
  name: String,
  count: String?,
  artColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  accent: Color = if (artColor == Theme.colors.highlight) Theme.colors.primary else Theme.colors.highlight,
  art: @Composable BoxScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val press = rememberPressProgress(interactionSource)
  val shape = Theme.shapes.sm

  Column(
    modifier =
      modifier
        .pressIntoShadow(
          progress = press,
          elevation = Theme.elevation.md,
          shape = shape,
          shadowColor = Theme.colors.shadow,
          cast = ShadowCast.Diagonal,
        ).clip(shape)
        .background(Theme.colors.surface, shape)
        .border(Theme.borders.regular, Theme.colors.outline, shape)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        ),
  ) {
    Box(
      Modifier
        .fillMaxWidth()
        .aspectRatio(ArtAspect)
        .background(artColor),
      contentAlignment = Alignment.Center,
      content = art,
    )
    // The art is the tile's band, so it ends in an accent line as the band of a banded card does.
    Separator(color = accent, thickness = Theme.sizes.groupAccent)
    Separator(thickness = Theme.borders.regular)
    // The tile is white, so its text takes the paper colours, whose muted text reads on white.
    CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
      Column(
        Modifier.padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
      ) {
        Text(name, style = Theme.typography.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (count != null) {
          Text(count, color = Theme.colors.contentMuted, style = Theme.typography.caption, maxLines = 1)
        }
      }
    }
  }
}

@Preview
@Composable
private fun CategoryTilePreview() {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.lg)) {
      CategoryTile(
        name = "Decks",
        count = "4 packs",
        artColor = Theme.colors.secondary,
        onClick = {},
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.Card, tint = Theme.colors.onSecondary, size = Theme.sizes.iconPlay)
      }
    }
  }
}
