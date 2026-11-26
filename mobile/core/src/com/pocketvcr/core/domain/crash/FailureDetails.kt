package com.pocketvcr.core.domain.crash

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** What filmstrip said about a failure: the codec that was running, the platform's code, and the rest. */
data class FailureDetail(
  val decoder: String?,
  val code: String?,
  val context: Map<String, String>,
)

/**
 * Holds what filmstrip said about the latest playback failure and the latest export failure until the
 * app reports it. Filmstrip tells its listeners just before the failure reaches the app, so the report
 * that follows takes it. One left untaken (a failure the app does not report) goes stale after
 * [freshFor], so it is not pinned on a later, unrelated failure.
 */
@OptIn(ExperimentalAtomicApi::class)
class FailureDetails(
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

  /** The detail held for [trigger], once: a second call gets null. Null too when it has gone stale. */
  fun take(trigger: FailureTrigger): FailureDetail? {
    var taken: Held? = null
    held.update { current ->
      taken = current[trigger]
      current - trigger
    }
    return taken?.takeIf { it.at.elapsedNow() <= freshFor }?.detail
  }
}

/** Sends every failure with what filmstrip said about it, when it said something. */
class DetailedCrashReporter(
  private val reporter: CrashReporter,
  private val details: FailureDetails,
) : CrashReporter by reporter {
  override fun captureFailure(failure: MediaFailure) =
    reporter.captureFailure(failure.with(details.take(failure.trigger)))
}
