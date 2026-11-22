package com.pocketvcr.feature.config.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.ConfigServer
import com.pocketvcr.core.domain.config.RemoteConfigSource
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/** The api on android and ios, [NoRemoteConfigSource] on desktop and web. */
internal expect fun platformRemoteConfigSource(server: ConfigServer): RemoteConfigSource

@BindingContainer
@ContributesTo(AppScope::class)
internal object RemoteConfigSourceModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideRemoteConfigSource(server: ConfigServer): RemoteConfigSource = platformRemoteConfigSource(server)
}
