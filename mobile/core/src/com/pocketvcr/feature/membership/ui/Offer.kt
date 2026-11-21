package com.pocketvcr.feature.membership.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.domain.Purchase

@Immutable
internal sealed interface Prices {
  data object Loading : Prices

  /** The store did not answer. */
  data object Unavailable : Prices

  /** An item that is not on sale in this store has no price. */
  data class Loaded(
    val prices: StorePrices,
  ) : Prices {
    constructor(card: DisplayPrice?) : this(StorePrices(listOfNotNull(card?.let { StoreItem.Card to it }).toMap()))
  }
}

internal suspend fun MembershipRepository.loadPrices(): Prices = prices()?.let(Prices::Loaded) ?: Prices.Unavailable

/** What a screen shows while the store is asked: the prices it last gave, so nothing loads in after. */
internal val MembershipRepository.shownPrices: Prices
  get() = knownPrices.value?.let(Prices::Loaded) ?: Prices.Loading

/** What an item's buy button says, wherever it is. */
@Immutable
internal sealed interface Offer {
  /** The customer has it, so there is nothing to sell. */
  data object Owned : Offer

  data object OnHold : Offer

  data object Buying : Offer

  data object Loading : Offer

  data object Offline : Offer

  data object NotOnSale : Offer

  data class Buy(
    val price: DisplayPrice,
  ) : Offer
}

internal fun offerOf(
  item: StoreItem,
  standing: Standing,
  prices: Prices,
  purchase: Purchase,
): Offer =
  when {
    standing.has(item) -> {
      Offer.Owned
    }
    purchase == Purchase.InProgress -> {
      Offer.Buying
    }
    item in standing.holds -> {
      Offer.OnHold
    }
    else -> {
      when (prices) {
        Prices.Loading -> Offer.Loading
        Prices.Unavailable -> Offer.Offline
        is Prices.Loaded -> prices.prices[item]?.let(Offer::Buy) ?: Offer.NotOnSale
      }
    }
  }
