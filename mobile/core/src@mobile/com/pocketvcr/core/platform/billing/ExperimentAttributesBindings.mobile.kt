package com.pocketvcr.core.platform.billing

internal actual fun platformExperimentAttributes(billing: Billing): ExperimentAttributes =
  RevenueCatExperimentAttributes(billing)
