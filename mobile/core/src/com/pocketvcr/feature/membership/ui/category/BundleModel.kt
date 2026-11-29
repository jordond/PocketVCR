package com.pocketvcr.feature.membership.ui.category

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleController
import com.pocketvcr.feature.membership.ui.SaleState
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.launch

@AssistedInject
internal class BundleModel(
  @Assisted kind: PackKind,
  repository: MembershipRepository,
  private val sale: SaleController,
  seeStore: SeeStore,
) : UiStateViewModel<BundleModel.State, BundleModel.Event>(
    State(repository.standing.value, StoreItem.Bundle(kind), sale = sale.now),
  ) {
  init {
    repository.standing.mergeState { state, standing -> state.copy(standing = standing) }
    sale.state.mergeState { state, sale -> state.copy(sale = sale) }
    loadPrices()
    viewModelScope.launch { seeStore() }
    sale.viewed(state.value.bundle)
  }

  fun loadPrices() {
    viewModelScope.launch { sale.loadPrices() }
  }

  fun buy() {
    val bundle = state.value.bundle
    val offer = state.value.offer
    viewModelScope.launch { if (sale.buy(bundle, offer)) emit(Event.Bought(bundle)) }
  }

  fun checkHold() {
    val offer = state.value.offer
    viewModelScope.launch { sale.checkHold(offer) }
  }

  fun dismissNotice() = sale.dismissNotice()

  fun buyAgain() {
    val bundle = state.value.bundle
    val offer = state.value.offer
    viewModelScope.launch { if (sale.buyAgain(bundle, offer)) emit(Event.Bought(bundle)) }
  }

  @Immutable
  internal data class State(
    val standing: Standing,
    val bundle: StoreItem.Bundle,
    val sale: SaleState = SaleState(),
  ) {
    val offer: ItemOffer = sale.offer(bundle, standing)
  }

  internal sealed interface Event {
    data class Bought(
      val bundle: StoreItem.Bundle,
    ) : Event
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(kind: PackKind): BundleModel
  }
}
