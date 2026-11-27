package com.pocketvcr.core.domain.analytics

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * A number of videos or tapes, as a usage count carries it: never the number itself. The wire names
 * are `CountBuckets` in `packages/shared/src/analytics-events.ts`.
 */
enum class CountBucket(
  val wire: String,
) {
  None("0"),
  One("1"),
  Few("2-3"),
  Several("4-6"),
  Many("7+"),
  ;

  companion object {
    fun of(count: Int): CountBucket =
      when {
        count <= 0 -> None
        count == 1 -> One
        count <= 3 -> Few
        count <= 6 -> Several
        else -> Many
      }
  }
}

/** A length of time, as a usage count carries it: a tape's, what was watched, how long a copy took. */
enum class DurationBucket(
  val wire: String,
) {
  UnderHalfMinute("<30s"),
  UnderTwoMinutes("<2m"),
  UnderTenMinutes("<10m"),
  UnderHalfHour("<30m"),
  HalfHourOrMore("30m+"),
  ;

  companion object {
    fun of(duration: Duration): DurationBucket =
      when {
        duration < 30.seconds -> UnderHalfMinute
        duration < 2.minutes -> UnderTwoMinutes
        duration < 10.minutes -> UnderTenMinutes
        duration < 30.minutes -> UnderHalfHour
        else -> HalfHourOrMore
      }
  }
}

/** Whole days since the app was first opened. */
enum class DaysBucket(
  val wire: String,
) {
  Today("0"),
  One("1"),
  UnderAWeek("2-6"),
  UnderAMonth("7-29"),
  AMonthOrMore("30+"),
  ;

  companion object {
    fun of(days: Int): DaysBucket =
      when {
        days <= 0 -> Today
        days == 1 -> One
        days <= 6 -> UnderAWeek
        days <= 29 -> UnderAMonth
        else -> AMonthOrMore
      }
  }
}
