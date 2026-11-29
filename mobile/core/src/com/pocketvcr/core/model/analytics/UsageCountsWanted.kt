package com.pocketvcr.core.model.analytics

internal fun usageCountsWanted(
  on: Boolean,
  debugBuild: Boolean,
  inDebugBuilds: Boolean,
  automation: Boolean,
): Boolean = on && !automation && (!debugBuild || inDebugBuilds)
