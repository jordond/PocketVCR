package com.pocketvcr.core.model.membership

import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.StoreItem

internal sealed interface RestoreOutcome {
  /**
   * Holds in [items] everything this account has, which is never empty.
   */
  data class Restored(
    val items: Set<StoreItem>,
  ) : RestoreOutcome

  data object NothingToRestore : RestoreOutcome

  data class Failed(
    val failure: BillingFailure,
  ) : RestoreOutcome
}
