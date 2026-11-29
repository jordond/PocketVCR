package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.platform.app.debugBuild
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

// RevenueCat's public SDK key, meant to ship in the app.
private val AndroidApiKey: RevenueCatApiKey? = RevenueCatApiKey("REDACTED")

internal actual fun platformBilling(
  choice: BillingEnvironmentChoice,
  scope: CoroutineScope,
  main: CoroutineDispatcher,
): Billing = revenueCatBilling(storeApiKey = AndroidApiKey, choice, scope, main, isDebugBuild = debugBuild)
