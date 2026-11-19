package com.pocketvcr.feature.membership.ui.gate

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.domain.BuyFlow
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.Prices
import com.pocketvcr.feature.membership.ui.loadPrices
import com.pocketvcr.feature.membership.ui.offerOf
import com.pocketvcr.feature.membership.ui.shownPrices
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The members-only sheet, which every gate opens and no screen owns. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class GateModel(
  private val repository: MembershipRepository,
  private val buyFlow: BuyFlow,
) : UiStateViewModel<GateModel.State, GateModel.Event>(
    State(standing = repository.standing.value, storeOpen = repository.storeOpen),
  ) {
  private var loading: Job? = null

  init {
    // A card that arrives while the sheet is up leaves it nothing to offer.
    repository.standing.mergeState { state, standing ->
      state.copy(standing = standing, gate = state.gate.takeUnless { standing.isMember })
    }
    buyFlow.purchase.mergeState { state, purchase -> state.copy(purchase = purchase) }
  }

  fun open(gate: Gate) {
    if (state.value.standing.isMember) return
    updateState { it.copy(gate = gate) }
    if (state.value.storeOpen && state.value.prices !is Prices.Loaded) loadPrices()
  }

  /**
   * The kit's sheet hides itself whenever it is dismissed, so this always follows it: a gate that
   * stayed set behind a hidden sheet would never open again. A purchase that is under way goes on
   * and is celebrated all the same.
   */
  fun close() = updateState { it.copy(gate = null) }

  fun buy() {
    if (state.value.offer !is Offer.Buy) return
    viewModelScope.launch {
      if (buyFlow.buy(StoreItem.Card)) {
        updateState { it.copy(gate = null) }
        emit(Event.Joined)
      }
    }
  }

  fun dismissNotice() = buyFlow.dismiss()

  fun buyAgain() {
    buyFlow.dismiss()
    buy()
  }

  private fun loadPrices() {
    if (loading?.isActive == true) return
    updateState { it.copy(prices = repository.shownPrices) }
    loading =
      viewModelScope.launch {
        val prices = repository.loadPrices()
        updateState { it.copy(prices = prices) }
      }
  }

  @Immutable
  internal data class State(
    val standing: Standing,
    val storeOpen: Boolean,
    /** The gate the sheet is open for, or null while it is closed. */
    val gate: Gate? = null,
    val prices: Prices = Prices.Loading,
    val purchase: Purchase = Purchase.Idle,
  ) {
    val offer: Offer = offerOf(StoreItem.Card, standing, prices, purchase)
  }

  internal sealed interface Event {
    data object Joined : Event
  }
}
