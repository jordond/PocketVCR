package app.bekindrewind.core.di

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import kotlin.time.TimeSource

@BindingContainer
@ContributesTo(AppScope::class)
object AppBindings {
  @Provides
  fun provideTimeSource(): TimeSource.WithComparableMarks = TimeSource.Monotonic
}
