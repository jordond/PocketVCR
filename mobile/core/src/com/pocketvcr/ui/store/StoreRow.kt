package com.pocketvcr.ui.store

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.pressIntoShadow
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalColors
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.ui.membership.MembershipCard

/**
 * Shows why the row is shown in [overline], as a flyer does. With [tagOnCorner] the tag stands half over the row's
 * top edge and takes no room from the name: the row starts half a tag lower. Without [onClick] the row is no button
 * of its own, for a card that takes the press for it.
 */
@Composable
internal fun StoreRow(
  name: String,
  line: String?,
  onClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
  thumbnailWidth: Dp = Theme.sizes.storeThumb,
  color: Color = Theme.colors.surface,
  tag: (@Composable () -> Unit)? = null,
  overline: String? = null,
  tagOnCorner: Boolean = false,
  thumbnail: @Composable BoxScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val press = rememberPressProgress(interactionSource)
  val shape = Theme.shapes.sm
  // Read on the ground the row stands on, before its content takes the paper colours.
  val shadow = Theme.colors.shadow
  val outline = Theme.colors.outline
  // Half a tag, one line of tag type in its padding, so it follows the system's text size.
  val tagLine =
    with(LocalDensity.current) {
      Theme.typography.tag.lineHeight
        .toDp()
    }
  val overhang = if (tagOnCorner && tag != null) (tagLine + Theme.spacing.xxs * 2) / 2 else 0.dp

  // The row is white or the highlight, so its content takes the paper colours and ink: on the night ground the
  // content colour would be the night's paper, which does not read on the highlight.
  CompositionLocalProvider(
    LocalColors provides Ground.Paper.colors,
    LocalContentColor provides Ground.Paper.colors.content,
  ) {
    Box(
      modifier
        .fillMaxWidth()
        .padding(top = overhang)
        .pressIntoShadow(
          progress = press,
          elevation = Theme.elevation.md,
          shape = shape,
          shadowColor = shadow,
          cast = ShadowCast.Diagonal,
        ).then(
          if (onClick != null) {
            Modifier.clickable(
              interactionSource = interactionSource,
              indication = null,
              role = Role.Button,
              onClick = onClick,
            )
          } else {
            Modifier
          },
        ),
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color, shape)
            .border(Theme.borders.regular, outline, shape)
            .heightIn(min = Theme.sizes.storeThumb + Theme.spacing.md)
            .padding(horizontal = Theme.spacing.sm)
            .padding(top = max(Theme.spacing.xs, overhang), bottom = Theme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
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
        if (!tagOnCorner) tag?.invoke()
      }
      if (tagOnCorner && tag != null) {
        // Drawn after the row and outside its clip, so it stands over the row's edge.
        Box(Modifier.align(Alignment.TopEnd).offset(x = -Theme.spacing.sm, y = -overhang)) { tag() }
      }
    }
  }
}

private class StoreRowProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Till, Ground.Aisle, Ground.Night)
}

@Composable
private fun StoreRowSamples() {
  Column(
    Modifier.padding(Theme.spacing.lg),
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
      name = "Membership card",
      line = "Unlimited shelf, 1080p, no watermark",
      onClick = {},
      thumbnailWidth = Theme.sizes.cardRow,
      tag = { PriceTag("USD 4.99") },
      tagOnCorner = true,
    ) {
      MembershipCard(since = null)
    }
    StoreRow(
      name = "Membership card",
      line = "Unlimited shelf, 1080p, no watermark",
      onClick = {},
      thumbnailWidth = Theme.sizes.cardRow,
      color = Theme.colors.highlight,
      tag = { PriceTag("USD 4.99", color = Theme.colors.surface) },
      overline = "Members only",
      tagOnCorner = true,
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

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun StoreRowPreview(
  @PreviewParameter(StoreRowProvider::class) ground: Ground,
) {
  PreviewTheme(ground = ground, fillWindow = false) { StoreRowSamples() }
}

@LargeTextPreview
@Composable
private fun StoreRowLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { StoreRowSamples() }
}
