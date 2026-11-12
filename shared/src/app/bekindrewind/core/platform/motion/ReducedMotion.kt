package app.bekindrewind.core.platform.motion

import app.bekindrewind.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

interface ReducedMotion {
  /** Whether the system asks for less animation. */
  val enabled: StateFlow<Boolean>
}

internal expect fun platformReducedMotion(): ReducedMotion

@BindingContainer
@ContributesTo(AppScope::class)
internal object ReducedMotionModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideReducedMotion(): ReducedMotion = platformReducedMotion()
}

internal object NoReducedMotion : ReducedMotion {
  override val enabled: StateFlow<Boolean> = MutableStateFlow(false)
}
