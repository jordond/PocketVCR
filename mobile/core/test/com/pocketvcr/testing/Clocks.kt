package com.pocketvcr.testing

import kotlinx.coroutines.test.TestScope
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/**
 * A clock that says [now] until a test moves it.
 */
internal class SetClock(
  var now: Instant,
) : Clock {
  override fun now(): Instant = now
}

/**
 * A clock that starts at [start] and moves on with the test's virtual time, so a delay the test
 * skips over shows on the clock too.
 */
internal fun TestScope.schedulerClock(start: Instant): Clock =
  object : Clock {
    override fun now(): Instant = start + testScheduler.currentTime.milliseconds
  }
