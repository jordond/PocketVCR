package com.pocketvcr.core.model.crash

internal fun crashReportsWanted(
  on: Boolean,
  debugBuild: Boolean,
  inDebugBuilds: Boolean,
): Boolean = on && (!debugBuild || inDebugBuilds)
