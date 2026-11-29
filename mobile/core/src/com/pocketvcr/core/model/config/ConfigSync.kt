package com.pocketvcr.core.model.config

import kotlin.time.Instant

internal data class ConfigSync(
  // When the server last answered with a document or a "not modified". Null until it has.
  val lastSyncedAt: Instant? = null,
  val raw: String? = null,
  // In memory for this run only. The other two are stored.
  val last: SyncOutcome? = null,
)
