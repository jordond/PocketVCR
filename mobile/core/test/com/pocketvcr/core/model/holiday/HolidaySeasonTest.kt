package com.pocketvcr.core.model.holiday

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class HolidaySeasonTest {
  @Test
  fun of_nov30_isOutOfSeason() {
    assertEquals(null, HolidaySeason.of(LocalDate(2026, 11, 30)))
  }

  @Test
  fun of_dec1AndDec31_areThatYearsSeason() {
    assertEquals(2026, HolidaySeason.of(LocalDate(2026, 12, 1)))
    assertEquals(2026, HolidaySeason.of(LocalDate(2026, 12, 31)))
  }

  @Test
  fun of_jan6_belongsToTheSeasonOfTheDecemberBefore() {
    assertEquals(2026, HolidaySeason.of(LocalDate(2027, 1, 3)))
    assertEquals(2026, HolidaySeason.of(LocalDate(2027, 1, 6)))
  }

  @Test
  fun of_jan7_isOutOfSeason() {
    assertEquals(null, HolidaySeason.of(LocalDate(2027, 1, 7)))
  }

  @Test
  fun nextChange_inEachPartOfTheYear_isTheNextBoundary() {
    assertEquals(LocalDate(2027, 1, 7), HolidaySeason.nextChange(LocalDate(2027, 1, 2)))
    assertEquals(LocalDate(2027, 12, 1), HolidaySeason.nextChange(LocalDate(2027, 1, 7)))
    assertEquals(LocalDate(2027, 12, 1), HolidaySeason.nextChange(LocalDate(2027, 7, 14)))
    assertEquals(LocalDate(2028, 1, 7), HolidaySeason.nextChange(LocalDate(2027, 12, 1)))
    assertEquals(LocalDate(2028, 1, 7), HolidaySeason.nextChange(LocalDate(2027, 12, 31)))
  }

  @Test
  fun override_inSeasonOutsideTheSeason_takesTheSeasonThatEnded() {
    assertEquals(2026, HolidaySeasonOverride.InSeason.seasonOn(LocalDate(2027, 7, 14)))
    assertEquals(2027, HolidaySeasonOverride.InSeason.seasonOn(LocalDate(2027, 12, 14)))
  }

  @Test
  fun override_outOfSeasonInDecember_isOutOfSeason() {
    assertEquals(null, HolidaySeasonOverride.OutOfSeason.seasonOn(LocalDate(2026, 12, 14)))
  }

  @Test
  fun override_auto_followsTheDate() {
    assertEquals(2026, HolidaySeasonOverride.Auto.seasonOn(LocalDate(2026, 12, 14)))
    assertEquals(null, HolidaySeasonOverride.Auto.seasonOn(LocalDate(2027, 7, 14)))
  }
}
