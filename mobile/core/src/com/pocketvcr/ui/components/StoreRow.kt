package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.Dp
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.pressIntoShadow
import com.pocketvcr.ui.kit.rememberPressProgress
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors

/**
 * A thing for sale or owned, as a row of the store: a thumbnail, a name, a line under it and a tag
 * at the end. An [overline] over the name says why the row is shown, as a flyer's does. The card sits in one at [MembershipCard]'s row size and every pack sits in one at
 * the thumbnail size. It presses into its shadow and reports a tap.
 */
@Composable
fun StoreRow(
  name: String,
  line: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  thumbnailWidth: Dp = Theme.sizes.storeThumb,
  color: Color = Theme.colors.surface,
  tag: (@Composable () -> Unit)? = null,
  overline: String? = null,
  thumbnail: @Composable BoxScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val press = rememberPressProgress(interactionSource)
  val shape = Theme.shapes.sm

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .pressIntoShadow(
          progress = press,
          elevation = Theme.elevation.md,
          shape = shape,
          shadowColor = Theme.colors.shadow,
          cast = ShadowCast.Diagonal,
        ).clip(shape)
        .background(color, shape)
        .border(Theme.borders.regular, Theme.colors.outline, shape)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          role = Role.Button,
          onClick = onClick,
        ).heightIn(min = Theme.sizes.storeThumb + Theme.spacing.md)
        .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // The row is white or the highlight, so what is in it takes the paper colours, whose muted text reads on both.
    CompositionLocalProvider(LocalColors provides Ground.Paper.colors) {
      Box(Modifier.width(thumbnailWidth), contentAlignment = Alignment.Center, content = thumbnail)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
        if (overline != null) {
          Text(
            overline,
            color = Theme.colors.primaryText,
            style = Theme.typography.caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(name, style = Theme.typography.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (line != null) {
          Text(
            line,
            color = Theme.colors.contentMuted,
            style = Theme.typography.caption,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      tag?.invoke()
    }
  }
}

@Preview
@Composable
private fun StoreRowPreview() {
  Theme {
    Column(
      Modifier.background(Theme.colors.ground).padding(Theme.spacing.lg),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
    ) {
      StoreRow(
        name = "Membership card",
        line = "Unlimited shelf, 1080p, no watermark",
        onClick = {},
        thumbnailWidth = Theme.sizes.cardRow,
        tag = { PriceTag("USD 4.99") },
      ) {
        MembershipCard(since = null)
      }
      StoreRow(
        name = "Deck: The Rec Room",
        line = "A 1978 console TV, top-loader and remote.",
        onClick = {},
        tag = { StandingTag("Yours") },
      ) {
        Icon(Icons.Card)
      }
    }
  }
}
