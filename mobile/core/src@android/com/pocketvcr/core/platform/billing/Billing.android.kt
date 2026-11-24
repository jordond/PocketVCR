package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.platform.app.debugBuild
import kotlinx.coroutines.CoroutineScope

/** The public SDK key of the Google Play app in the RevenueCat project. */
private val AndroidApiKey: RevenueCatApiKey? = RevenueCatApiKey("REDACTED")

internal actual fun platformBilling(
  choice: BillingStoreChoice,
  scope: CoroutineScope,
): Billing = revenueCatBilling(storeApiKey = AndroidApiKey, choice, scope, isDebugBuild = debugBuild)
