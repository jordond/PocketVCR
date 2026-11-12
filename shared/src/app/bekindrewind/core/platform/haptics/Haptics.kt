package app.bekindrewind.core.platform.haptics

import app.bekindrewind.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

enum class HapticPattern {
  /** A light button click. */
  Tick,

  /** The heavy stop of the mechanism. */
  Clunk,

  /** A cassette seating softly. */
  Thud,

  /** The end of the tape. */
  DoubleTick,
}

interface Haptics {
  /** False where the device cannot vibrate, which is desktop and web. */
  val available: Boolean

  /** Plays [pattern] from any thread. It does nothing when [available] is false. */
  fun play(pattern: HapticPattern)
}

internal expect fun platformHaptics(): Haptics

@BindingContainer
@ContributesTo(AppScope::class)
internal object HapticsModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideHaptics(): Haptics = platformHaptics()
}

internal object NoHaptics : Haptics {
  override val available: Boolean = false

  override fun play(pattern: HapticPattern) = Unit
}
