package com.pocketvcr.feature.membership.ui

import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.domain.store.loadPrices
import com.pocketvcr.core.model.analytics.PurchaseFrom
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.feature.membership.domain.PurchaseController
import com.pocketvcr.feature.membership.domain.page
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/**
 * Serves one Model that sells, which starts its state from [now], merges [state] into it, and runs the
 * suspending commands in its scope, on the main thread.
 */
@Inject
internal class SaleController(
  private val repository: MembershipRepository,
  private val purchaseController: PurchaseController,
) {
  private val current = MutableStateFlow(SaleState(prices = repository.knownPrices.value.shownPrices()))
  private var askingPrices = false

  var pricesAnswered = false
    private set

  val state: Flow<SaleState> =
    combine(current, purchaseController.purchase) { sale, purchase -> sale.copy(purchase = purchase) }

  /**
   * Lets a page draw the prices the store last gave from its first frame.
   */
  val now: SaleState
    get() = current.value.copy(purchase = purchaseController.purchase.value)

  fun viewed(item: StoreItem) = purchaseController.viewed(item)

  /**
   * Does nothing while the prices are being asked for already. A store that never answered is counted.
   */
  suspend fun loadPrices() {
    if (askingPrices) return
    askingPrices = true
    try {
      repository.loadPrices().collect { prices ->
        if (prices == PricesState.Unavailable) purchaseController.pricesFailed()
        current.update { it.copy(prices = prices) }
      }
      pricesAnswered = current.value.prices is PricesState.Loaded
    } finally {
      askingPrices = false
    }
  }

  /**
   * True when [item] was bought. Nothing is bought unless [offer], what the button says now, is [ItemOffer.Buy].
   */
  suspend fun buy(
    item: StoreItem?,
    offer: ItemOffer,
    from: PurchaseFrom? = null,
  ): Boolean {
    if (item == null || offer !is ItemOffer.Buy) return false
    return purchaseController.buy(item, from ?: item.page)
  }

  suspend fun buyAgain(
    item: StoreItem?,
    offer: ItemOffer,
    from: PurchaseFrom? = null,
  ): Boolean {
    purchaseController.dismiss()
    return buy(item, offer, from)
  }

  /**
   * Asks the store whether an order on hold went through, when [offer] says it is on hold. The store says
   * the same of a waiting order and a declined one, so a hold would otherwise never end for a declined
   * one. Asking again ends it either way: the item comes back, or the hold goes and it can be bought.
   */
  suspend fun checkHold(offer: ItemOffer) {
    if (offer != ItemOffer.OnHold || current.value.checkingHold) return
    current.update { it.copy(checkingHold = true) }
    try {
      repository.restore()
    } finally {
      current.update { it.copy(checkingHold = false) }
    }
  }

  fun dismissNotice() = purchaseController.dismiss()
}

private fun StorePrices?.shownPrices(): PricesState = this?.let(PricesState::Loaded) ?: PricesState.Loading
