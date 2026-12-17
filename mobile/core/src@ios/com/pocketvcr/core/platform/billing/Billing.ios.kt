package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.platform.app.IosBuildValues
import com.pocketvcr.core.platform.app.debugBuild
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

private val IosApiKey: RevenueCatApiKey? = RevenueCatApiKey.of(IosBuildValues.RevenueCat)

internal actual fun platformBilling(
  choice: BillingEnvironmentChoice,
  scope: CoroutineScope,
  main: CoroutineDispatcher,
): Billing = revenueCatBilling(storeApiKey = IosApiKey, choice, scope, main, isDebugBuild = debugBuild)
