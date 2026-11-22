package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.domain.config.ExperimentAttributes

internal actual fun platformExperimentAttributes(billing: Billing): ExperimentAttributes =
  RevenueCatExperimentAttributes(billing)
