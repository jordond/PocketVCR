package com.pocketvcr.core

import kotlin.time.Clock
import kotlin.time.Instant

/** A clock that says [now] until a test moves it. */
class SetClock(
  var now: Instant,
) : Clock {
  override fun now(): Instant = now
}
