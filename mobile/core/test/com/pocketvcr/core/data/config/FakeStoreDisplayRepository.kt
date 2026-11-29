package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.StoreDisplayState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal class FakeStoreDisplayRepository(
  initial: StoreDisplayState? = StoreDisplayState(),
) : StoreDisplayRepository {
  override val state = MutableStateFlow(initial)

  override suspend fun dismiss(promo: PromoId) =
    state.update {
      it.orEmpty().let { s ->
        s.copy(
          dismissed =
            s.dismissed + promo,
        )
      }
    }

  override suspend fun see(promos: Collection<PromoId>) =
    state.update {
      it.orEmpty().let { s ->
        s.copy(
          seen =
            s.seen + promos,
        )
      }
    }

  override suspend fun forget() {
    state.value = StoreDisplayState()
  }
}

private fun StoreDisplayState?.orEmpty() = this ?: StoreDisplayState()
