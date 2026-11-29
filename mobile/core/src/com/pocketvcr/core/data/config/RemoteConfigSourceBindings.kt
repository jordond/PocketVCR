package com.pocketvcr.core.data.config

import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

internal expect fun platformRemoteConfigSource(server: ApiServer): RemoteConfigSource

@BindingContainer
@ContributesTo(AppScope::class)
internal object RemoteConfigSourceBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideRemoteConfigSource(server: ApiServer): RemoteConfigSource = platformRemoteConfigSource(server)
}
