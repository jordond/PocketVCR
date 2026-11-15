package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.platform.app.debugBuild

/** The public SDK key of the Google Play app in the RevenueCat project. */
private val AndroidApiKey: RevenueCatApiKey? = null

internal actual fun platformBilling(): Billing =
  revenueCatBilling(storeApiKey = AndroidApiKey, isDebugBuild = debugBuild)
