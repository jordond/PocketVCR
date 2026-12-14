package com.pocketvcr.core.domain.holiday

import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.model.holiday.HolidaySeasonOverride
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.testing.SetClock
import com.pocketvcr.testing.schedulerClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val Zone = TimeZone.of("America/Toronto")

class DefaultHolidayThemeTest {
  private val settings = FakeSettingsRepository(AppSettings())
  private val foreground = FakeAppForeground()

  private fun TestScope.theme(clock: Clock): DefaultHolidayTheme =
    DefaultHolidayTheme(clock, { Zone }, settings, foreground, backgroundScope).also { runCurrent() }

  private fun TestScope.themeOn(date: LocalDate): DefaultHolidayTheme = theme(SetClock(date.atStartOfDayIn(Zone)))

  @Test
  fun nov30_isOutOfSeason() =
    runTest {
      val theme = themeOn(LocalDate(2026, 11, 30))

      assertNull(theme.season.value)
      assertFalse(theme.shown.value)
    }

  @Test
  fun dec1Dec31AndJan6_areInSeasonAndShown() =
    runTest {
      for (date in listOf(LocalDate(2026, 12, 1), LocalDate(2026, 12, 31), LocalDate(2027, 1, 6))) {
        val theme = themeOn(date)

        assertEquals(2026, theme.season.value, "on $date")
        assertTrue(theme.shown.value, "on $date")
      }
    }

  @Test
  fun shown_beforeTheStoredSettingsAreRead_staysOff() =
    runTest {
      val reading = CompletableDeferred<AppSettings>()
      val unread =
        object : SettingsRepository {
          override val settings = MutableStateFlow(AppSettings())

          override suspend fun stored(): AppSettings = reading.await()

          override suspend fun update(block: (AppSettings) -> AppSettings) = settings.update(block)
        }
      val clock = SetClock(LocalDate(2026, 12, 14).atStartOfDayIn(Zone))
      val theme = DefaultHolidayTheme(clock, { Zone }, unread, foreground, backgroundScope).also { runCurrent() }
      assertFalse(theme.shown.value)

      unread.settings.value = AppSettings(holidayOffFor = 2026)
      reading.complete(unread.settings.value)
      runCurrent()

      assertFalse(theme.shown.value)
      assertEquals(2026, theme.season.value)
    }

  @Test
  fun automation_isReadAtOnce_withNoCollectorBetween() =
    runTest {
      val theme = themeOn(LocalDate(2026, 12, 14))

      theme.setAutomation(true)

      assertNull(theme.season.value)
      assertFalse(theme.shown.value)
    }

  @Test
  fun jan7_isOutOfSeason() =
    runTest {
      val theme = themeOn(LocalDate(2027, 1, 7))

      assertNull(theme.season.value)
      assertFalse(theme.shown.value)
    }

  @Test
  fun setOn_offInSeason_holdsForTheRestOfIt_andComesBackNextSeason() =
    runTest {
      val clock = SetClock(LocalDate(2026, 12, 14).atStartOfDayIn(Zone))
      val theme = theme(clock)

      theme.setOn(false)
      runCurrent()
      assertEquals(2026, settings.settings.value.holidayOffFor)
      assertFalse(theme.shown.value)

      clock.now = LocalDate(2027, 1, 2).atStartOfDayIn(Zone)
      foreground.arrive()
      runCurrent()
      assertEquals(2026, theme.season.value)
      assertFalse(theme.shown.value)

      clock.now = LocalDate(2027, 12, 1).atStartOfDayIn(Zone)
      foreground.arrive()
      runCurrent()
      assertEquals(2027, theme.season.value)
      assertTrue(theme.shown.value)
    }

  @Test
  fun setOn_onAgain_clearsTheSeasonItWasOffFor() =
    runTest {
      settings.settings.value = AppSettings(holidayOffFor = 2026)
      val theme = themeOn(LocalDate(2026, 12, 14))
      assertFalse(theme.shown.value)

      theme.setOn(true)
      runCurrent()

      assertNull(settings.settings.value.holidayOffFor)
      assertTrue(theme.shown.value)
    }

  @Test
  fun automation_inSeason_isNeverShown() =
    runTest {
      val theme = themeOn(LocalDate(2026, 12, 14))

      theme.setAutomation(true)
      runCurrent()

      assertNull(theme.season.value)
      assertFalse(theme.shown.value)
    }

  @Test
  fun localMidnightIntoJan7_takesTheThemeAwayWhileOpen() =
    runTest {
      val beforeMidnight = LocalDateTime(2027, 1, 6, 23, 59, 30).toInstant(Zone)
      val theme = theme(schedulerClock(beforeMidnight))
      assertTrue(theme.shown.value)

      advanceTimeBy(29.seconds)
      runCurrent()
      assertTrue(theme.shown.value)

      advanceTimeBy(2.seconds)
      runCurrent()
      assertNull(theme.season.value)
      assertFalse(theme.shown.value)
    }

  @Test
  fun override_inSeasonInJuly_showsTheTheme() =
    runTest {
      val theme = themeOn(LocalDate(2027, 7, 14))

      theme.setOverride(HolidaySeasonOverride.InSeason)
      runCurrent()

      assertTrue(theme.shown.value)
      assertEquals(HolidaySeasonOverride.InSeason, theme.override.value)
    }

  @Test
  fun override_outOfSeasonInDecember_hidesTheTheme() =
    runTest {
      val theme = themeOn(LocalDate(2026, 12, 14))

      theme.setOverride(HolidaySeasonOverride.OutOfSeason)
      runCurrent()

      assertNull(theme.season.value)
      assertFalse(theme.shown.value)
    }

  @Test
  fun noArrival_stillLooksAgainWithinTheHour() =
    runTest {
      val clock = SetClock(LocalDate(2027, 1, 6).atStartOfDayIn(Zone))
      val theme = theme(clock)

      clock.now = LocalDate(2027, 1, 8).atStartOfDayIn(Zone)
      advanceTimeBy(61.minutes)
      runCurrent()

      assertFalse(theme.shown.value)
    }
}
