package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.RemoteConfig

internal sealed interface FetchOutcome {
  data class Changed(
    val config: RemoteConfig,
    val tag: ConfigTag?,
    val raw: String,
  ) : FetchOutcome

  data object NotModified : FetchOutcome

  /**
   * Means no answer, or one that cannot be read. The app keeps what it has.
   */
  data object Failed : FetchOutcome

  /**
   * Means there is no server to ask here: web, desktop, or the store closed.
   */
  data object None : FetchOutcome
}
