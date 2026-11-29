package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.platform.app.BuildConfig
import com.pocketvcr.core.platform.app.debugBuild
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

private val AndroidApiKey: RevenueCatApiKey? = RevenueCatApiKey.of(BuildConfig.RevenueCatAndroid)

internal actual fun platformBilling(
  choice: BillingEnvironmentChoice,
  scope: CoroutineScope,
  main: CoroutineDispatcher,
): Billing = revenueCatBilling(storeApiKey = AndroidApiKey, choice, scope, main, isDebugBuild = debugBuild)
