package com.pocketvcr.core.di

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.Qualifier
import kotlinx.coroutines.CoroutineDispatcher

/** For file work. Common code has no Dispatchers.IO, and the web has no files to wait for. */
@Qualifier
annotation class IoDispatcher

internal expect fun platformIoDispatcher(): CoroutineDispatcher

@BindingContainer
@ContributesTo(AppScope::class)
object IoDispatcherBindings {
  @Provides
  @IoDispatcher
  fun provideIoDispatcher(): CoroutineDispatcher = platformIoDispatcher()
}
