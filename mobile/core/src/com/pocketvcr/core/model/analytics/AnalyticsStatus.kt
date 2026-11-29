package com.pocketvcr.core.model.analytics

/**
 * Shows the pipeline's counts since launch in the internal settings.
 */
internal data class AnalyticsStatus(
  // Null while none has been made or the switch is off.
  val id: String? = null,
  // Waiting in memory and on disk.
  val queued: Int = 0,
  val sent: Int = 0,
  val dropped: Int = 0,
  val lastError: String? = null,
)
