package com.pocketvcr.core.platform.background

/**
 * A worker stops the export it started, not a newer one that replaced it.
 */
internal fun <T : Any> shouldCancelExport(
  started: T,
  running: T?,
): Boolean = running != null && running === started
