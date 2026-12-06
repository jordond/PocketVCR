package com.pocketvcr.feature.membership.ui.store

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.SeeStore
import com.pocketvcr.core.domain.membership.RestoreController
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.domain.store.loadPrices
import com.pocketvcr.core.model.membership.RestoreState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.store.Pack
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class StoreModel(
  private val repository: MembershipRepository,
  private val restoreController: RestoreController,
  settings: SettingsRepository,
  seeStore: SeeStore,
) : UiStateViewModel<StoreModel.State, StoreModel.Event>(
    State(repository.standing.value, repository.stocked, repository.storeOpen, settings.settings.value),
  ) {
  private var loading: Job? = null

  init {
    repository.standing.mergeState { state, standing -> state.copy(standing = standing) }
    settings.settings.mergeState { state, stored -> state.copy(settings = stored) }
    restoreController.state.mergeState { state, restore -> state.copy(restore = restore) }
    loadPrices()
    viewModelScope.launch { seeStore() }
  }

  fun loadPrices() {
    if (loading?.isActive == true) return
    loading =
      repository
        .loadPrices()
        .onEach { prices -> updateState { it.copy(prices = prices) } }
        .launchIn(viewModelScope)
  }

  /**
   * The store is asked only here, when the customer asks.
   */
  fun restore() {
    viewModelScope.launch { if (restoreController.restore()) emit(Event.Restored) }
  }

  fun dismissRestoreNotice() = restoreController.dismiss()

  @Immutable
  internal data class State(
    val standing: Standing,
    val stocked: Set<Pack>,
    val storeOpen: Boolean,
    val settings: AppSettings = AppSettings(),
    val prices: PricesState = PricesState.Loading,
    val restore: RestoreState = RestoreState(),
  ) {
    /**
     * The deck and the sounds, which are app-wide. A sleeve and a format are per tape, and are never in use.
     */
    val inUse: Set<Pack>
      get() = setOf(settings.deckStyle.pack, settings.sounds(standing::owns).pack)

    val membersShelf: MembersTag?
      get() = membersTag(storeOpen, standing)
  }

  internal sealed interface Event {
    data object Restored : Event
  }
}

internal enum class MembersTag {
  WithTheCard,
  Yours,
}

/**
 * Tags the members' shelf, or gives null where the store is closed, which hides it.
 */
internal fun membersTag(
  storeOpen: Boolean,
  standing: Standing,
): MembersTag? =
  when {
    !storeOpen -> null
    standing.owns(Pack.MembersCase) -> MembersTag.Yours
    else -> MembersTag.WithTheCard
  }
