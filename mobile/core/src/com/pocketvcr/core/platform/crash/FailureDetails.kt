package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.FailureDetail
import com.pocketvcr.core.model.crash.FailureTrigger
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Holds filmstrip's detail on the latest playback and export failure until the app reports it. Filmstrip
 * tells its listeners just before the failure reaches the app. One left untaken goes stale after
 * [freshFor], so it is not pinned on a later, unrelated failure.
 */
@OptIn(ExperimentalAtomicApi::class)
internal class FailureDetails(
  private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
  private val freshFor: Duration = 5.seconds,
) {
  private class Held(
    val detail: FailureDetail,
    val at: ComparableTimeMark,
  )

  private val held = AtomicReference<Map<FailureTrigger, Held>>(emptyMap())

  fun record(
    trigger: FailureTrigger,
    detail: FailureDetail,
  ) {
    val entry = Held(detail, timeSource.markNow())
    held.update { it + (trigger to entry) }
  }

  /**
   * Gives null on a second call, and once it has gone stale.
   */
  fun take(trigger: FailureTrigger): FailureDetail? {
    var taken: Held? = null
    held.update { current ->
      taken = current[trigger]
      current - trigger
    }
    return taken?.takeIf { it.at.elapsedNow() <= freshFor }?.detail
  }
}
