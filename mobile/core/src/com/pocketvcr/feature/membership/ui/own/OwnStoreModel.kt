package com.pocketvcr.feature.membership.ui.own

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleController
import com.pocketvcr.feature.membership.ui.SaleState
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.launch

@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class OwnStoreModel(
  repository: MembershipRepository,
  private val sale: SaleController,
  seeStore: SeeStore,
) : UiStateViewModel<OwnStoreModel.State, OwnStoreModel.Event>(
    State(repository.standing.value, repository.stocked, sale.now),
  ) {
  init {
    repository.standing.mergeState { state, standing -> state.copy(standing = standing) }
    sale.state.mergeState { state, sale -> state.copy(sale = sale) }
    loadPrices()
    viewModelScope.launch { seeStore() }
    sale.viewed(StoreItem.OwnTheStore)
  }

  fun loadPrices() {
    viewModelScope.launch { sale.loadPrices() }
  }

  fun buy() {
    val offer = state.value.offer
    viewModelScope.launch { if (sale.buy(StoreItem.OwnTheStore, offer)) emit(Event.Bought) }
  }

  fun checkHold() {
    val offer = state.value.offer
    viewModelScope.launch { sale.checkHold(offer) }
  }

  fun dismissNotice() = sale.dismissNotice()

  fun buyAgain() {
    val offer = state.value.offer
    viewModelScope.launch { if (sale.buyAgain(StoreItem.OwnTheStore, offer)) emit(Event.Bought) }
  }

  @Immutable
  internal data class State(
    val standing: Standing,
    val stocked: Set<Pack>,
    val sale: SaleState = SaleState(),
  ) {
    val offer: ItemOffer = sale.offer(StoreItem.OwnTheStore, standing)
  }

  internal sealed interface Event {
    data object Bought : Event
  }
}
