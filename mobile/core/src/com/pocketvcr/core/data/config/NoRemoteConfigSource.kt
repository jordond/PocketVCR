package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.ConfigContext

internal object NoRemoteConfigSource : RemoteConfigSource {
  override suspend fun fetch(
    context: ConfigContext,
    tag: ConfigTag?,
  ): FetchOutcome = FetchOutcome.None
}
