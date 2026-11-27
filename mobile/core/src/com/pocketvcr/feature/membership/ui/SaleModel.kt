package com.pocketvcr.feature.membership.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.domain.BuyFlow
import com.pocketvcr.feature.membership.domain.Purchase
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A page that sells one item: the card's, a pack's and Own the Store's. They differ in what they
 * show and are the same in how they buy.
 */
internal abstract class SaleModel(
  private val repository: MembershipRepository,
  private val buyFlow: BuyFlow,
  seeStore: SeeStore,
  item: StoreItem?,
) : UiStateViewModel<SaleModel.State, SaleModel.Event>(State(repository.standing.value, item)) {
  private var loading: Job? = null

  init {
    repository.standing.mergeState { state, standing -> state.copy(standing = standing) }
    buyFlow.purchase.mergeState { state, purchase -> state.copy(purchase = purchase) }
    loadPrices()
    viewModelScope.launch { seeStore() }
    item?.let(buyFlow::viewed)
  }

  /** [item] is null for a pack that comes with the app, which has nothing to sell. */
  protected fun sell(item: StoreItem?) {
    if (item != null && item != state.value.item) buyFlow.viewed(item)
    updateState { it.copy(item = item) }
  }

  fun loadPrices() {
    if (loading?.isActive == true) return
    updateState { it.copy(prices = repository.shownPrices) }
    loading =
      viewModelScope.launch {
        val prices = repository.loadPrices()
        if (prices == Prices.Unavailable) buyFlow.pricesFailed()
        updateState { it.copy(prices = prices) }
      }
  }

  fun buy() {
    val item = state.value.item ?: return
    if (state.value.offer !is Offer.Buy) return
    viewModelScope.launch { if (buyFlow.buy(item)) emit(Event.Bought(item)) }
  }

  /**
   * The store says the same of an order that is waiting and one that was declined, so a hold
   * would otherwise never end for a declined one. Asking the store again ends it either way: the
   * item comes back, or the hold goes and it can be bought.
   */
  fun checkHold() {
    if (state.value.offer != Offer.OnHold || state.value.checkingHold) return
    updateState { it.copy(checkingHold = true) }
    viewModelScope.launch {
      try {
        repository.restore()
      } finally {
        updateState { it.copy(checkingHold = false) }
      }
    }
  }

  fun dismissNotice() = buyFlow.dismiss()

  fun buyAgain() {
    buyFlow.dismiss()
    buy()
  }

  @Immutable
  internal data class State(
    val standing: Standing,
    val item: StoreItem?,
    val prices: Prices = Prices.Loading,
    val purchase: Purchase = Purchase.Idle,
    val checkingHold: Boolean = false,
  ) {
    val offer: Offer = item?.let { offerOf(it, standing, prices, purchase) } ?: Offer.Owned
  }

  internal sealed interface Event {
    data class Bought(
      val item: StoreItem,
    ) : Event
  }
}
