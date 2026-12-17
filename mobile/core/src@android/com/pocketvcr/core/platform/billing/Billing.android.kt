package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.platform.app.AndroidBuildValues
import com.pocketvcr.core.platform.app.debugBuild
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

private val AndroidApiKey: RevenueCatApiKey? = RevenueCatApiKey.of(AndroidBuildValues.RevenueCat)

internal actual fun platformBilling(
  choice: BillingEnvironmentChoice,
  scope: CoroutineScope,
  main: CoroutineDispatcher,
): Billing = revenueCatBilling(storeApiKey = AndroidApiKey, choice, scope, main, isDebugBuild = debugBuild)
