package com.pocketvcr.core.platform.storage

import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

internal fun interface FreeSpace {
  fun bytes(): Long?
}

internal expect fun platformFreeSpace(): FreeSpace

@BindingContainer
@ContributesTo(AppScope::class)
internal object FreeSpaceBindings {
  @Provides
  fun provideFreeSpace(): FreeSpace = platformFreeSpace()
}
