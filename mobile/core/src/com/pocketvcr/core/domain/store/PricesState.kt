package com.pocketvcr.core.domain.store

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

@Immutable
internal sealed interface PricesState {
  /**
   * Null while there are none: loading, or the store never answered.
   */
  val shown: StorePrices?
    get() = null

  data object Loading : PricesState

  /**
   * The store did not answer, and never has.
   */
  data object Unavailable : PricesState

  /**
   * An item not on sale in this store has no price.
   */
  data class Loaded(
    val prices: StorePrices,
  ) : PricesState {
    constructor(card: DisplayPrice?) : this(StorePrices(listOfNotNull(card?.let { StoreItem.Card to it }).toMap()))

    override val shown: StorePrices
      get() = prices
  }
}

/**
 * Asks the store for its prices. The flow first gives the prices it last gave, or [PricesState.Loading] when it never
 * has, so nothing loads in after. Then it gives its answer now: the last prices again when it does not answer, and
 * [PricesState.Unavailable] only when it never has. It ends after the answer.
 */
internal fun MembershipRepository.loadPrices(): Flow<PricesState> =
  flow {
    emit(knownPrices.value?.let(PricesState::Loaded) ?: PricesState.Loading)
    emit(prices()?.let(PricesState::Loaded) ?: PricesState.Unavailable)
  }
