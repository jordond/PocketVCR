package com.pocketvcr.app.di

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.CoroutineDispatcher

internal expect fun platformIoDispatcher(): CoroutineDispatcher

@BindingContainer
@ContributesTo(AppScope::class)
internal object IoDispatcherBindings {
  @Provides
  @IoDispatcher
  fun provideIoDispatcher(): CoroutineDispatcher = platformIoDispatcher()
}
