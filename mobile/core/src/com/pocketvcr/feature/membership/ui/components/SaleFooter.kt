package com.pocketvcr.feature.membership.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_check_hold
import com.pocketvcr.resources.store_try_again
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.theme.Theme

/**
 * The foot of a page that sells one item: the buy button and its line, with "Check again" under
 * an order on hold and "Try again" when the store did not answer.
 */
@Composable
internal fun SaleFooter(
  offer: Offer,
  copy: SaleCopy,
  caption: String?,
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
    BuyButton(offer = offer, copy = copy, caption = caption, onBuy = onBuy)
    if (offer == Offer.OnHold) {
      Button(
        text = Res.string.card_check_hold,
        onClick = onCheckHold,
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
        loading = checkingHold,
        elevation = Theme.elevation.sm,
      )
    }
    if (offer == Offer.Offline) {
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
