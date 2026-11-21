package com.pocketvcr.feature.membership.ui.store

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.RestoreFlow
import com.pocketvcr.core.domain.membership.RestoreState
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.feature.membership.ui.Prices
import com.pocketvcr.feature.membership.ui.loadPrices
import com.pocketvcr.feature.membership.ui.shownPrices
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Lists what is sold, for the store and for a category of it (screens.md sections 10b and 10f). Each thing is bought on its own page. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class StoreModel(
  private val repository: MembershipRepository,
  private val restoreFlow: RestoreFlow,
  settings: SettingsRepository,
  seeStore: SeeStore,
) : UiStateViewModel<StoreModel.State, StoreModel.Event>(
    State(repository.standing.value, repository.stocked, settings.settings.value),
  ) {
  private var loading: Job? = null

  init {
    repository.standing.mergeState { state, standing -> state.copy(standing = standing) }
    settings.settings.mergeState { state, stored -> state.copy(settings = stored) }
    restoreFlow.state.mergeState { state, restore -> state.copy(restore = restore) }
    loadPrices()
    viewModelScope.launch { seeStore() }
  }

  fun loadPrices() {
    if (loading?.isActive == true) return
    updateState { it.copy(prices = repository.shownPrices) }
    loading =
      viewModelScope.launch {
        val prices = repository.loadPrices()
        updateState { it.copy(prices = prices) }
      }
  }

  /** The store is asked only here, when the customer asks. */
  fun restore() {
    viewModelScope.launch { if (restoreFlow.restore()) emit(Event.Restored) }
  }

  fun dismissRestoreNotice() = restoreFlow.dismiss()

  @Immutable
  internal data class State(
    val standing: Standing,
    val stocked: Set<Pack>,
    val settings: AppSettings = AppSettings(),
    val prices: Prices = Prices.Loading,
    val restore: RestoreState = RestoreState(),
  ) {
    /**
     * The packs chosen now, which a category marks "In use": the deck and the sounds, which are
     * app-wide. A sleeve and a format are per tape, and are never in use.
     */
    val inUse: Set<Pack>
      get() = setOf(settings.deckStyle.pack, settings.sounds(standing::owns).pack)
  }

  internal sealed interface Event {
    data object Restored : Event
  }
}
