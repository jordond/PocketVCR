package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.export.ui.CopyOffer
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_offer_card_line
import com.pocketvcr.resources.export_offer_card_title
import com.pocketvcr.ui.store.PriceTag
import com.pocketvcr.ui.store.StoreRow
import com.pocketvcr.ui.store.StoreTargetArt
import com.pocketvcr.ui.store.artWidth
import com.pocketvcr.ui.store.storeLine
import com.pocketvcr.ui.store.storeName
import org.jetbrains.compose.resources.stringResource

/**
 * The card speaks to the copy just made, so it has its own words. Any other target is named as the store names it.
 */
@Composable
internal fun CopyOfferRow(
  offer: CopyOffer,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val target = offer.target
  val card = target == StoreTarget.Card
  StoreRow(
    name = stringResource(if (card) Res.string.export_offer_card_title else target.storeName),
    line = stringResource(if (card) Res.string.export_offer_card_line else target.storeLine(offer.member)),
    onClick = onClick,
    // The shadow hangs past the row's end, so the row leaves it room.
    modifier = modifier.fillMaxWidth().padding(end = Theme.elevation.md),
    thumbnailWidth = target.artWidth,
    color = Theme.colors.highlight,
    tag = offer.price?.let { price -> { PriceTag(price.formatted, color = Theme.colors.surface) } },
    tagOnCorner = true,
  ) {
    StoreTargetArt(target)
  }
}

private class CopyOfferProvider : PreviewParameterProvider<CopyOffer> {
  override val values =
    sequenceOf(
      CopyOffer(StoreTarget.Card, DisplayPrice("USD 4.99"), member = false),
      CopyOffer(StoreTarget.OwnTheStore, DisplayPrice("USD 14.99"), member = true),
      CopyOffer(StoreTarget.Card, price = null, member = false),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun CopyOfferRowPreview(
  @PreviewParameter(CopyOfferProvider::class) offer: CopyOffer,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    CopyOfferRow(offer, onClick = {})
  }
}

@LargeTextPreview
@Composable
private fun CopyOfferRowLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    CopyOfferRow(
      CopyOffer(StoreTarget.Card, DisplayPrice("USD 4.99"), member = false),
      onClick = {},
      Modifier.padding(Theme.spacing.md),
    )
  }
}
