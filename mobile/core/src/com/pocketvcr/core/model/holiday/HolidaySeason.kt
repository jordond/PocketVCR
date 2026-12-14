package com.pocketvcr.core.model.holiday

import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

private const val LastDayInJanuary = 6

/**
 * Runs the holiday theme's season from Dec 1 to Jan 6 inclusive. Keys a season by the year its December falls in,
 * so Jan 3, 2027 belongs to season 2026.
 */
internal object HolidaySeason {
  /**
   * Gives the season key [date] falls in, or null outside Dec 1 to Jan 6.
   */
  fun of(date: LocalDate): Int? =
    when {
      date.month == Month.DECEMBER -> date.year
      date.month == Month.JANUARY && date.day <= LastDayInJanuary -> date.year - 1
      else -> null
    }

  /**
   * Gives the next date after [date] on which the season starts (Dec 1) or ends (Jan 7).
   */
  fun nextChange(date: LocalDate): LocalDate {
    val ends = LocalDate(date.year, Month.JANUARY, LastDayInJanuary + 1)
    val starts = LocalDate(date.year, Month.DECEMBER, 1)
    return when {
      date < ends -> ends
      date < starts -> starts
      else -> LocalDate(date.year + 1, Month.JANUARY, LastDayInJanuary + 1)
    }
  }
}

/**
 * Forces the season on or off for QA in a debug build. Held in memory only, so it never outlasts the run.
 */
internal enum class HolidaySeasonOverride {
  Auto,
  InSeason,
  OutOfSeason,
  ;

  /**
   * Gives the season key on [date]. [InSeason] outside the season takes the season that ended last, so a
   * choice made under it never carries into a real season.
   */
  fun seasonOn(date: LocalDate): Int? =
    when (this) {
      Auto -> HolidaySeason.of(date)
      InSeason -> HolidaySeason.of(date) ?: (date.year - 1)
      OutOfSeason -> null
    }
}
