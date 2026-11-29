package com.pocketvcr.app.di

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.MainDispatcher
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

@BindingContainer
@ContributesTo(AppScope::class)
internal object MainDispatcherBindings {
  @Provides
  @MainDispatcher
  fun provideMainDispatcher(): CoroutineDispatcher = Dispatchers.Main
}
