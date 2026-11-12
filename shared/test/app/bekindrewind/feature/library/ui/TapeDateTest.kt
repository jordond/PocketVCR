package app.bekindrewind.feature.library.ui

import app.bekindrewind.ui.theme.SleeveColor
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

private val Toronto = TimeZone.of("America/Toronto")

class TapeDateTest {
  private fun at(
    hour: Int,
    zone: TimeZone = TimeZone.UTC,
  ): TapeDate = LocalDateTime(2024, 8, 14, hour, 30).toInstant(zone).toTapeDate(zone)

  @Test
  fun toTapeDate_readsTheDateInTheGivenZone() {
    assertEquals(
      TapeDate(Month.AUGUST, 14, 2024, DayOfWeek.WEDNESDAY, PartOfDay.Evening),
      at(hour = 19, zone = Toronto),
    )
  }

  @Test
  fun toTapeDate_lateInTheEveningInAZoneBehindUtc_isStillThatDay() {
    val instant = LocalDateTime(2024, 8, 14, 23, 30).toInstant(Toronto)

    assertEquals(14, instant.toTapeDate(Toronto).day)
    assertEquals(15, instant.toTapeDate(TimeZone.UTC).day)
  }

  @Test
  fun partOfDay_changesAtFiveNoonFiveAndNine() {
    val parts = listOf(4, 5, 11, 12, 16, 17, 20, 21, 0).map { at(it).partOfDay }

    assertEquals(
      listOf(
        PartOfDay.Night,
        PartOfDay.Morning,
        PartOfDay.Morning,
        PartOfDay.Afternoon,
        PartOfDay.Afternoon,
        PartOfDay.Evening,
        PartOfDay.Evening,
        PartOfDay.Night,
        PartOfDay.Night,
      ),
      parts,
    )
  }

  @Test
  fun sleeveColorAt_whenATapeIsAdded_keepsTheColoursOfTheOlderTapes() {
    val before = List(3) { sleeveColorAt(it, count = 3) }
    val after = List(4) { sleeveColorAt(it, count = 4) }

    assertEquals(before, after.drop(1))
  }

  @Test
  fun sleeveColorAt_goesThroughEveryColourBeforeRepeating() {
    val count = SleeveColor.entries.size
    val colors = List(count) { sleeveColorAt(it, count) }

    assertEquals(SleeveColor.entries.toSet(), colors.toSet())
    assertEquals(sleeveColorAt(count, count + 1), sleeveColorAt(0, count + 1))
  }
}
