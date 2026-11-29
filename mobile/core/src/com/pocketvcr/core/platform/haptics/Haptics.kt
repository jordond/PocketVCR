package com.pocketvcr.core.platform.haptics

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.MainDispatcher
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

internal enum class HapticPattern {
  Tick,

  Clunk,

  Thud,

  DoubleTick,
}

internal interface Haptics {
  /**
   * False on desktop and web.
   */
  val available: Boolean

  /**
   * Callable from any thread.
   */
  fun play(pattern: HapticPattern)
}

internal expect fun platformHaptics(
  scope: CoroutineScope,
  main: CoroutineDispatcher,
): Haptics

@BindingContainer
@ContributesTo(AppScope::class)
internal object HapticsBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideHaptics(
    scope: CoroutineScope,
    @MainDispatcher main: CoroutineDispatcher,
  ): Haptics = platformHaptics(scope, main)
}

internal object NoHaptics : Haptics {
  override val available: Boolean = false

  override fun play(pattern: HapticPattern) = Unit
}
