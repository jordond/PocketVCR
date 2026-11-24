package com.pocketvcr.core.platform.billing

import kotlinx.coroutines.CoroutineScope

internal actual fun platformBilling(
  choice: BillingStoreChoice,
  scope: CoroutineScope,
): Billing = NoBilling
