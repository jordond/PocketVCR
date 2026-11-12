package app.bekindrewind.core.platform.files

import app.bekindrewind.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

fun interface FreeSpace {
  /** Null where it cannot be known. */
  fun bytes(): Long?
}

internal expect fun platformFreeSpace(): FreeSpace

@BindingContainer
@ContributesTo(AppScope::class)
internal object FreeSpaceModule {
  @Provides
  fun provideFreeSpace(): FreeSpace = platformFreeSpace()
}
