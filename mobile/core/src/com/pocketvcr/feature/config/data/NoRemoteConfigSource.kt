package com.pocketvcr.feature.config.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.ConfigContext
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.RemoteConfigSource
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** There is no server yet, so the app stays on the stored document or the default. */
@ContributesBinding(AppScope::class)
@Inject
internal class NoRemoteConfigSource : RemoteConfigSource {
  override suspend fun fetch(context: ConfigContext): RemoteConfig? = null
}
