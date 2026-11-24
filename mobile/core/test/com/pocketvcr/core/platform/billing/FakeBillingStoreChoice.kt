package com.pocketvcr.core.platform.billing

import kotlinx.coroutines.flow.MutableStateFlow

class FakeBillingStoreChoice(
  override val available: Boolean = true,
) : BillingStoreChoice {
  override val store = MutableStateFlow(BillingStore.Test)

  override suspend fun choose(store: BillingStore) {
    if (available) this.store.value = store
  }
}
