package com.pocketvcr.feature.membership.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.text.FittedText
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.previewPrice
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_off_not_on_sale
import com.pocketvcr.resources.card_off_offline
import com.pocketvcr.resources.card_off_pending
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// Null for a button that can buy or is working.
private val ItemOffer.offLabel: StringResource?
  get() =
    when (this) {
      ItemOffer.Offline -> Res.string.card_off_offline
      ItemOffer.NotOnSale -> Res.string.card_off_not_on_sale
      ItemOffer.OnHold -> Res.string.card_off_pending
      ItemOffer.Owned, ItemOffer.Buying, ItemOffer.Loading, is ItemOffer.Buy -> null
    }

/**
 * Once the item is owned there is no button.
 */
@Composable
internal fun BuyButton(
  offer: ItemOffer,
  copy: SaleCopy,
  onBuy: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (offer == ItemOffer.Owned) return
  val working = offer == ItemOffer.Buying || offer == ItemOffer.Loading
  val workingLabel =
    stringResource(if (offer == ItemOffer.Buying) copy.buying else copy.loading)
  Button(
    onClick = onBuy,
    modifier =
      modifier
        .then(if (working) Modifier.semantics { contentDescription = workingLabel } else Modifier)
        .fillMaxWidth(),
    size = ButtonSize.Large,
    enabled = offer is ItemOffer.Buy || working,
    loading = working,
  ) {
    val off = offer.offLabel
    // The label carries the price, so on a narrow phone it shrinks to stay whole on its one line.
    FittedText(
      text =
        when {
          offer is ItemOffer.Buy -> stringResource(copy.buy, offer.price.formatted)
          off != null -> stringResource(off)
          else -> workingLabel
        },
      maxLines = 1,
    )
  }
}

private class BuyButtonProvider : PreviewParameterProvider<ItemOffer> {
  override val values =
    sequenceOf(
      ItemOffer.Buy(previewPrice()),
      ItemOffer.Loading,
      ItemOffer.Offline,
      ItemOffer.NotOnSale,
      ItemOffer.Buying,
      ItemOffer.OnHold,
      ItemOffer.Owned,
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun BuyButtonPreview(
  @PreviewParameter(BuyButtonProvider::class) offer: ItemOffer,
) {
  PreviewTheme(fillWindow = false) {
    BuyButton(offer = offer, copy = SaleCopy.Card, onBuy = {})
  }
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun BuyButtonSmallPreview() {
  PreviewTheme(fillWindow = false) {
    BuyButton(offer = ItemOffer.Buy(previewPrice()), copy = SaleCopy.SleevesBundle, onBuy = {
    })
  }
}

@LargeTextPreview
@Composable
private fun BuyButtonLargeTextPreview() {
  PreviewTheme(fillWindow = false) {
    BuyButton(offer = ItemOffer.Buy(previewPrice()), copy = SaleCopy.Card, onBuy = {
    })
  }
}
