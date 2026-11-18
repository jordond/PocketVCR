package com.pocketvcr.core.platform.app

import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * How long the app's screen may be stopped before the app counts as behind. Turning the display,
 * or a change of theme or text size, stops the screen for a moment and starts it again, and that
 * is not leaving.
 */
val BackgroundGrace = 700.milliseconds

/**
 * Whether the app is in front. Work the system stopped while the app was behind is taken up again
 * when it is in front, since nothing else would start it before the next launch.
 */
interface AppForeground {
  /** False until the app's root is first shown, and once the app has been behind for [BackgroundGrace]. */
  val inFront: StateFlow<Boolean>

  /**
   * How many times the app has come to the front: its first showing, and each return after it was
   * behind. A count and not an event, so a leaving and a return that fall while a collector is busy
   * still show as a change.
   */
  val arrivals: StateFlow<Int>
}

/** The lifecycle is the screen's to see, so the app's root says here when it is shown and when it is hidden. */
interface AppShown {
  fun shown()

  fun hidden()
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<AppForeground>())
@ContributesBinding(AppScope::class, binding = binding<AppShown>())
@Inject
internal class ShownAppForeground(
  scope: CoroutineScope,
) : AppForeground,
  AppShown {
  private val showing = MutableStateFlow(false)
  private val front = MutableStateFlow(false)
  private val arrived = MutableStateFlow(0)

  override val inFront: StateFlow<Boolean> = front
  override val arrivals: StateFlow<Int> = arrived

  init {
    // One collector decides, so a return that lands as the grace ends cannot be overwritten by it.
    scope.launch {
      showing.collectLatest { shown ->
        if (shown) {
          if (!front.getAndUpdate { true }) arrived.update { it + 1 }
        } else {
          delay(BackgroundGrace)
          front.value = false
        }
      }
    }
  }

  override fun shown() {
    showing.value = true
  }

  override fun hidden() {
    showing.value = false
  }
}
