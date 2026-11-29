package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.store.BillingFailure

internal sealed interface BillingRestoreOutcome {
  data class Restored(
    val entitlements: Entitlements,
  ) : BillingRestoreOutcome

  data class Failed(
    val failure: BillingFailure,
  ) : BillingRestoreOutcome
}
