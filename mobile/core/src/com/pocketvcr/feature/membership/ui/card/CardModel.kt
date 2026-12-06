package com.pocketvcr.feature.membership.ui.card

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.domain.tape.play.SettleFrame
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleController
import com.pocketvcr.feature.membership.ui.SaleState
import com.pocketvcr.feature.membership.ui.pack.PackSample
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class CardModel(
  repository: MembershipRepository,
  private val sale: SaleController,
  private val tapes: TapeRepository,
  private val labels: TapeLabels,
  private val settleFrame: SettleFrame,
  seeStore: SeeStore,
) : UiStateViewModel<CardModel.State, CardModel.Event>(State(repository.standing.value, sale.now)) {
  init {
    repository.standing.mergeState { state, standing -> state.copy(standing = standing) }
    sale.state.mergeState { state, sale -> state.copy(sale = sale) }
    loadPrices()
    viewModelScope.launch { seeStore() }
    sale.viewed(StoreItem.Card)
    showSample()
  }

  /**
   * Prints the members' case on the newest tape, in that tape's frame once its first video's shape is known.
   */
  private fun showSample() {
    viewModelScope.launch {
      val newest = tapes.tapes.first().firstOrNull()
      if (newest == null) {
        updateState { it.copy(sample = PackSample()) }
        return@launch
      }
      val tape = settleFrame(newest)
      updateState { it.copy(sample = PackSample(tape, pending = true)) }
      val picture = labels.picture(tape)
      updateState { it.copy(sample = PackSample(tape, picture)) }
    }
  }

  fun loadPrices() {
    viewModelScope.launch { sale.loadPrices() }
  }

  fun buy() {
    val offer = state.value.offer
    viewModelScope.launch { if (sale.buy(StoreItem.Card, offer)) emit(Event.Bought) }
  }

  fun checkHold() {
    val offer = state.value.offer
    viewModelScope.launch { sale.checkHold(offer) }
  }

  fun dismissNotice() = sale.dismissNotice()

  fun buyAgain() {
    val offer = state.value.offer
    viewModelScope.launch { if (sale.buyAgain(StoreItem.Card, offer)) emit(Event.Bought) }
  }

  @Immutable
  internal data class State(
    val standing: Standing,
    val sale: SaleState = SaleState(),
    val sample: PackSample = PackSample(pending = true),
  ) {
    val offer: ItemOffer = sale.offer(StoreItem.Card, standing)
  }

  internal sealed interface Event {
    data object Bought : Event
  }
}
