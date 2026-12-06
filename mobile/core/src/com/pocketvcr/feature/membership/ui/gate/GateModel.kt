package com.pocketvcr.feature.membership.ui.gate

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.GateAnswer
import com.pocketvcr.core.domain.membership.GateAside
import com.pocketvcr.core.domain.membership.GateRequest
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.GateOutcome
import com.pocketvcr.core.model.analytics.PurchaseFrom
import com.pocketvcr.core.model.analytics.ScreenKind
import com.pocketvcr.core.model.analytics.counted
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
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
internal class GateModel(
  repository: MembershipRepository,
  private val sale: SaleController,
  private val analytics: Analytics,
  gates: GateRequests,
) : UiStateViewModel<GateModel.State, GateModel.Event>(
    State(standing = repository.standing.value, storeOpen = repository.storeOpen, sale = sale.now),
  ) {
  init {
    // A card that arrives while the sheet is up leaves it nothing to offer.
    repository.standing.mergeState { state, standing ->
      state.copy(standing = standing, gate = state.gate.takeUnless { standing.isMember })
    }
    viewModelScope.launch {
      repository.standing.collect { if (it.isMember) answer(GateAnswer.Joined) }
    }
    sale.state.mergeState { state, sale -> state.copy(sale = sale) }
    viewModelScope.launch { gates.requests.collect(::open) }
  }

  /**
   * Holds the open sheet's request, so the screen that asked hears how the sheet closed.
   */
  private var asked: GateRequest? = null

  private fun answer(answer: GateAnswer) {
    asked?.answer(answer)
    asked = null
  }

  /**
   * Names the screen a gate is met on, for the count of which limit sells where. It is no part of [State]:
   * nothing draws it, and setting it on every navigation must not redraw the host.
   */
  private var screenOnTop: ScreenKind? = null

  fun onTop(screen: ScreenKind?) {
    screenOnTop = screen
  }

  private fun open(request: GateRequest) {
    if (state.value.standing.isMember) {
      request.answer(GateAnswer.Joined)
      return
    }
    val gate = request.gate
    if (state.value.gate != gate) {
      analytics.track(AnalyticsEvent.GateShown(gate.counted, screenOnTop ?: ScreenKind.Shelf))
    }
    answer(GateAnswer.Closed)
    asked = request
    updateState { it.copy(gate = gate, aside = request.aside) }
    if (state.value.storeOpen && !sale.pricesAnswered) viewModelScope.launch { sale.loadPrices() }
  }

  /**
   * Follows every dismiss, since the kit's sheet hides itself on one: a gate that stayed set behind a
   * hidden sheet would never open again. A purchase under way goes on and is celebrated all the same.
   */
  fun close() = closeAs(GateOutcome.Dismissed)

  fun notNow() = closeAs(GateOutcome.NotNow)

  /**
   * Takes the sheet's second way out, which is counted as a not now.
   */
  fun aside() {
    if (state.value.gate == null || asked?.aside == null) return
    answer(GateAnswer.Aside)
    closeAs(GateOutcome.NotNow)
  }

  private fun closeAs(outcome: GateOutcome) {
    state.value.gate?.let { analytics.track(AnalyticsEvent.GateClosed(it.counted, outcome)) }
    updateState { it.copy(gate = null) }
    answer(GateAnswer.Closed)
  }

  fun buy() {
    val offer = state.value.offer
    viewModelScope.launch { if (sale.buy(StoreItem.Card, offer, PurchaseFrom.Gate)) joined() }
  }

  fun dismissNotice() = sale.dismissNotice()

  fun buyAgain() {
    val offer = state.value.offer
    viewModelScope.launch { if (sale.buyAgain(StoreItem.Card, offer, PurchaseFrom.Gate)) joined() }
  }

  private fun joined() {
    state.value.gate?.let { analytics.track(AnalyticsEvent.GateClosed(it.counted, GateOutcome.Bought)) }
    updateState { it.copy(gate = null) }
    answer(GateAnswer.Joined)
    emit(Event.Joined)
  }

  @Immutable
  internal data class State(
    val standing: Standing,
    val storeOpen: Boolean,
    /**
     * Null while the sheet is closed.
     */
    val gate: Gate? = null,
    /**
     * Gives the open sheet's second way out, if the screen that asked has one. Kept after the sheet closes, so the
     * sheet keeps its words while it slides away.
     */
    val aside: GateAside? = null,
    val sale: SaleState = SaleState(),
  ) {
    val offer: ItemOffer = sale.offer(StoreItem.Card, standing)
  }

  internal sealed interface Event {
    data object Joined : Event
  }
}
