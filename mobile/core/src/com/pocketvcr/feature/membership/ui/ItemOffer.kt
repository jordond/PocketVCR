package com.pocketvcr.feature.membership.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.feature.membership.domain.PurchaseState

@Immutable
internal sealed interface ItemOffer {
  data object Owned : ItemOffer

  data object OnHold : ItemOffer

  data object Buying : ItemOffer

  data object Loading : ItemOffer

  data object Offline : ItemOffer

  data object NotOnSale : ItemOffer

  data class Buy(
    val price: DisplayPrice,
  ) : ItemOffer
}

internal fun offerOf(
  item: StoreItem,
  standing: Standing,
  prices: PricesState,
  purchase: PurchaseState,
): ItemOffer =
  when {
    standing.has(item) -> {
      ItemOffer.Owned
    }
    purchase == PurchaseState.InProgress -> {
      ItemOffer.Buying
    }
    item in standing.holds -> {
      ItemOffer.OnHold
    }
    else -> {
      when (prices) {
        PricesState.Loading -> ItemOffer.Loading
        PricesState.Unavailable -> ItemOffer.Offline
        is PricesState.Loaded -> prices.prices[item]?.let(ItemOffer::Buy) ?: ItemOffer.NotOnSale
      }
    }
  }
