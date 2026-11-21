package com.pocketvcr.feature.config.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.StoreDisplayRepository
import com.pocketvcr.core.domain.config.StoreDisplayState
import com.pocketvcr.core.platform.store.StoreFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private const val StoreName = "store_display"

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultStoreDisplayRepository(
  stores: StoreFactory,
  scope: CoroutineScope,
) : StoreDisplayRepository {
  private val store = stores.create(StoreName, StoreDisplayState.serializer(), StoreDisplayState())

  override val state: StateFlow<StoreDisplayState?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)

  override suspend fun dismiss(promo: PromoId) {
    store.update { it.copy(dismissed = it.dismissed + promo) }
  }

  override suspend fun see(promos: Collection<PromoId>) {
    if (promos.isEmpty()) return
    store.update { it.copy(seen = it.seen + promos) }
  }

  override suspend fun forget() {
    store.update { StoreDisplayState() }
  }
}
