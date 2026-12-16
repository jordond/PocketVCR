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

// Turning the display or a change of theme or text size stops the screen for a moment, and that is not leaving.
internal val BackgroundGrace = 700.milliseconds

/**
 * Work the system stopped while the app was behind is taken up again in front, since nothing else would start it.
 */
internal interface AppForeground {
  /**
   * Whether the root is shown right now, with no [BackgroundGrace]: for work that has to stop the moment it is not.
   */
  val showing: StateFlow<Boolean>

  /**
   * False until the root is first shown, and once the app has been behind for [BackgroundGrace].
   */
  val inFront: StateFlow<Boolean>

  /**
   * A count and not an event, so a leaving and a return while a collector is busy still show as a change.
   */
  val arrivals: StateFlow<Int>
}

/**
 * The lifecycle is the screen's to see, so the app's root reports here.
 */
internal interface AppShown {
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
  private val shownNow = MutableStateFlow(false)
  private val front = MutableStateFlow(false)
  private val arrived = MutableStateFlow(0)

  override val showing: StateFlow<Boolean> = shownNow
  override val inFront: StateFlow<Boolean> = front
  override val arrivals: StateFlow<Int> = arrived

  init {
    // One collector decides, so a return that lands as the grace ends cannot be overwritten by it.
    scope.launch {
      shownNow.collectLatest { shown ->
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
    shownNow.value = true
  }

  override fun hidden() {
    shownNow.value = false
  }
}
