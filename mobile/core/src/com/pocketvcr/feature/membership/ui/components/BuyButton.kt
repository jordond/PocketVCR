package com.pocketvcr.feature.membership.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.platform.billing.DisplayPrice
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_off_not_on_sale
import com.pocketvcr.resources.card_off_offline
import com.pocketvcr.resources.card_off_pending
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What a button that cannot buy says, or null for one that can or is working. */
private val Offer.offLabel: StringResource?
  get() =
    when (this) {
      Offer.Offline -> Res.string.card_off_offline
      Offer.NotOnSale -> Res.string.card_off_not_on_sale
      Offer.OnHold -> Res.string.card_off_pending
      Offer.Owned, Offer.Buying, Offer.Loading, is Offer.Buy -> null
    }

/**
 * An item's buy button with a line under it, on every page that sells one and in the members-only
 * sheet alike. Once the item is owned there is no button.
 */
@Composable
internal fun BuyButton(
  offer: Offer,
  copy: SaleCopy,
  caption: String?,
  onBuy: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (offer == Offer.Owned) return
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    val working = offer == Offer.Buying || offer == Offer.Loading
    val workingLabel =
      stringResource(if (offer == Offer.Buying) copy.buying else copy.loading)
    Button(
      onClick = onBuy,
      modifier = if (working) Modifier.semantics { contentDescription = workingLabel } else Modifier,
      size = ButtonSize.Large,
      enabled = offer is Offer.Buy || working,
      loading = working,
      fullWidth = true,
    ) {
      val off = offer.offLabel
      Text(
        text =
          when {
            offer is Offer.Buy -> stringResource(copy.buy, offer.price.formatted)
            off != null -> stringResource(off)
            else -> workingLabel
          },
        maxLines = 1,
      )
    }
    if (caption != null) {
      Text(
        caption,
        modifier = Modifier.fillMaxWidth(),
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
        textAlign = TextAlign.Center,
      )
    }
  }
}

internal class OfferProvider : PreviewParameterProvider<Offer> {
  override val values =
    sequenceOf(
      Offer.Buy(DisplayPrice("USD 4.99")),
      Offer.Loading,
      Offer.Offline,
      Offer.NotOnSale,
      Offer.Buying,
      Offer.OnHold,
      Offer.Owned,
    )
}

@Preview
@Composable
private fun BuyButtonPreview(
  @PreviewParameter(OfferProvider::class) offer: Offer,
) {
  Theme {
    Ground(Ground.Paper) {
      BuyButton(offer = offer, copy = SaleCopy.Card, caption = "Pay once. No subscription.", onBuy = {})
    }
  }
}
