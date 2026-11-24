package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.platform.app.debugBuild

/** The public SDK key of the App Store app in the RevenueCat project. */
private val IosApiKey: RevenueCatApiKey? = RevenueCatApiKey("REDACTED")

internal actual fun platformBilling(): Billing = revenueCatBilling(storeApiKey = IosApiKey, isDebugBuild = debugBuild)
