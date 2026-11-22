package com.pocketvcr.feature.config.data

import com.pocketvcr.core.domain.config.ConfigContext
import com.pocketvcr.core.domain.config.ConfigFetch
import com.pocketvcr.core.domain.config.ConfigTag
import com.pocketvcr.core.domain.config.RemoteConfigSource

/** Desktop and web ask no server, so the app stays on the stored document or the default. */
internal object NoRemoteConfigSource : RemoteConfigSource {
  override suspend fun fetch(
    context: ConfigContext,
    tag: ConfigTag?,
  ): ConfigFetch = ConfigFetch.None
}
