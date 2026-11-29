package com.pocketvcr.feature.membership.ui.store

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.foundation.pressIntoShadow
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.text.FittedText
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.ui.components.ItemTag
import com.pocketvcr.feature.membership.ui.itemStanding
import com.pocketvcr.feature.membership.ui.previewOwner
import com.pocketvcr.feature.membership.ui.previewPrices
import com.pocketvcr.feature.membership.ui.text
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.store_own_guest
import com.pocketvcr.resources.store_own_member
import com.pocketvcr.resources.store_own_owner
import com.pocketvcr.resources.store_own_title
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun OwnTheStoreBanner(
  standing: Standing,
  prices: PricesState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val press = rememberPressProgress(interactionSource)
  val shape = Theme.shapes.sm
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .pressIntoShadow(
          progress = press,
          elevation = Theme.elevation.md,
          shape = shape,
          shadowColor = Theme.colors.shadow,
          cast = ShadowCast.Diagonal,
        ).clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
    shape = shape,
    color = Theme.colors.primary,
  ) {
    Row(
      Modifier.padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.lg),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
        // Fitted, so a narrow phone at a large text size keeps each word whole.
        FittedText(
          text = stringResource(Res.string.store_own_title),
          style = Theme.typography.title,
          textAlign = TextAlign.Start,
        )
        Text(
          when {
            standing.ownership.ownsTheStore -> Res.string.store_own_owner
            standing.isMember -> Res.string.store_own_member
            else -> Res.string.store_own_guest
          },
          style = Theme.typography.caption,
        )
      }
      ItemTag(itemStanding(StoreItem.OwnTheStore, standing, prices))
    }
  }
}

private class PreviewOwnTheStoreBanner(
  val standing: Standing = Standing(),
  val prices: PricesState = PricesState.Loaded(previewPrices()),
)

private class OwnTheStoreBannerProvider : PreviewParameterProvider<PreviewOwnTheStoreBanner> {
  override val values =
    sequenceOf(
      PreviewOwnTheStoreBanner(),
      PreviewOwnTheStoreBanner(prices = PricesState.Loading),
      PreviewOwnTheStoreBanner(Standing(holds = setOf(StoreItem.OwnTheStore))),
      PreviewOwnTheStoreBanner(previewOwner()),
    )
}

@Composable
private fun OwnTheStoreBannerOf(banner: PreviewOwnTheStoreBanner) {
  PreviewTheme(Ground.Till, fillWindow = false) {
    OwnTheStoreBanner(
      standing = banner.standing,
      prices = banner.prices,
      onClick = {},
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun OwnTheStoreBannerPreview(
  @PreviewParameter(OwnTheStoreBannerProvider::class) banner: PreviewOwnTheStoreBanner,
) {
  OwnTheStoreBannerOf(banner)
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun OwnTheStoreBannerSmallPreview() {
  OwnTheStoreBannerOf(PreviewOwnTheStoreBanner())
}

@LargeTextPreview
@Composable
private fun OwnTheStoreBannerLargeTextPreview() {
  OwnTheStoreBannerOf(PreviewOwnTheStoreBanner())
}
