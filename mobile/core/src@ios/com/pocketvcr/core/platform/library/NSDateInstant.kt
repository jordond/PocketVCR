package com.pocketvcr.core.platform.library

import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970
import kotlin.time.Instant

// [toInstant] keeps a time to the millisecond, dropping what is finer.
internal const val IntervalMillisPerSecond = 1000

internal fun NSDate.toInstant(): Instant =
  Instant.fromEpochMilliseconds((timeIntervalSince1970 * IntervalMillisPerSecond).toLong())
