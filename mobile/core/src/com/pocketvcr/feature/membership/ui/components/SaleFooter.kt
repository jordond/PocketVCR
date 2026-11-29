package com.pocketvcr.feature.membership.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.previewPrice
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_check_hold
import com.pocketvcr.resources.store_try_again

@Composable
internal fun SaleFooter(
  offer: ItemOffer,
  copy: SaleCopy,
  checkingHold: Boolean,
  onBuy: () -> Unit,
  onCheckHold: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = Theme.spacing.screenSide).padding(end = Theme.elevation.sm),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    BuyButton(offer = offer, copy = copy, onBuy = onBuy)
    if (offer == ItemOffer.OnHold) {
      Button(
        text = Res.string.card_check_hold,
        onClick = onCheckHold,
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
        loading = checkingHold,
        elevation = Theme.elevation.sm,
      )
    }
    if (offer == ItemOffer.Offline) {
      Button(
        text = Res.string.store_try_again,
        onClick = onRetry,
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
        elevation = Theme.elevation.sm,
      )
    }
  }
}

private class PreviewSaleFooter(
  val offer: ItemOffer,
  val checkingHold: Boolean = false,
)

private class SaleFooterProvider : PreviewParameterProvider<PreviewSaleFooter> {
  override val values =
    sequenceOf(
      PreviewSaleFooter(ItemOffer.Buy(previewPrice())),
      PreviewSaleFooter(ItemOffer.Loading),
      PreviewSaleFooter(ItemOffer.Buying),
      PreviewSaleFooter(ItemOffer.OnHold),
      PreviewSaleFooter(ItemOffer.OnHold, checkingHold = true),
      PreviewSaleFooter(ItemOffer.Offline),
      PreviewSaleFooter(ItemOffer.NotOnSale),
    )
}

@Composable
private fun SaleFooterOf(footer: PreviewSaleFooter) {
  PreviewTheme(Ground.Till, fillWindow = false) {
    SaleFooter(
      offer = footer.offer,
      copy = SaleCopy.Card,
      checkingHold = footer.checkingHold,
      onBuy = {},
      onCheckHold = {},
      onRetry = {},
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun SaleFooterPreview(
  @PreviewParameter(SaleFooterProvider::class) footer: PreviewSaleFooter,
) {
  SaleFooterOf(footer)
}

@LargeTextPreview
@Composable
private fun SaleFooterLargeTextPreview() {
  SaleFooterOf(PreviewSaleFooter(ItemOffer.OnHold))
}
