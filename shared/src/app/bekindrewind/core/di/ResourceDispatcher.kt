package app.bekindrewind.core.di

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.Qualifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** For reading bundled resources; common code has no Dispatchers.IO. */
@Qualifier
annotation class ResourceDispatcher

@BindingContainer
@ContributesTo(AppScope::class)
object ResourceDispatcherBindings {
  @Provides
  @ResourceDispatcher
  fun provideResourceDispatcher(): CoroutineDispatcher = Dispatchers.Default
}
