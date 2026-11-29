package com.pocketvcr.feature.membership.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.feature.membership.domain.PurchaseState

@Immutable
internal data class SaleState(
  val prices: PricesState = PricesState.Loading,
  val purchase: PurchaseState = PurchaseState.Idle,
  val checkingHold: Boolean = false,
) {
  /**
   * [ItemOffer.Owned] when there is no item to sell.
   */
  fun offer(
    item: StoreItem?,
    standing: Standing,
  ): ItemOffer = item?.let { offerOf(it, standing, prices, purchase) } ?: ItemOffer.Owned
}
