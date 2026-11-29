package com.pocketvcr.app.di

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.ResourceDispatcher
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

@BindingContainer
@ContributesTo(AppScope::class)
internal object ResourceDispatcherBindings {
  @Provides
  @ResourceDispatcher
  fun provideResourceDispatcher(): CoroutineDispatcher = Dispatchers.Default
}
