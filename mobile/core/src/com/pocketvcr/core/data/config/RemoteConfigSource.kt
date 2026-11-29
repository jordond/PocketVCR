package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.ConfigContext

internal interface RemoteConfigSource {
  /**
   * Fetches the document meant for [context]. [tag] is the stored document's, which the source may be
   * told is still current. Never throws, except to pass a cancellation on.
   */
  suspend fun fetch(
    context: ConfigContext,
    tag: ConfigTag?,
  ): FetchOutcome
}
