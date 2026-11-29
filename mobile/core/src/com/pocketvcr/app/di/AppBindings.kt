package com.pocketvcr.app.di

import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.TimeSource

@BindingContainer
@ContributesTo(AppScope::class)
internal object AppBindings {
  @Provides
  fun provideTimeSource(): TimeSource.WithComparableMarks = TimeSource.Monotonic

  @Provides
  fun provideClock(): Clock = Clock.System

  @Provides
  fun provideTimeZone(): TimeZone = TimeZone.currentSystemDefault()

  @Provides
  @SingleIn(AppScope::class)
  fun provideAppCoroutineScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
