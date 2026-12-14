package com.pocketvcr.core.domain.holiday

import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.holiday.HolidaySeason
import com.pocketvcr.core.model.holiday.HolidaySeasonOverride
import com.pocketvcr.core.platform.app.AppForeground
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

// Looks at the date again at least this often, so a change of clock or time zone shows within the hour.
private val LongestWait = 1.hours

/**
 * Says whether the holiday theme shows: in season (Dec 1 to Jan 6) unless turned off for that season, and never
 * in a UI automation run.
 */
internal interface HolidayTheme {
  /**
   * The season key, or null out of season and in a UI automation run.
   */
  val season: StateFlow<Int?>

  val shown: StateFlow<Boolean>

  val override: StateFlow<HolidaySeasonOverride>

  /**
   * Hides the theme and the Holidays group for the run, so Maestro flows and store screenshots stay the same.
   */
  fun setAutomation(on: Boolean)

  /**
   * Forces the season for QA. Held in memory only.
   */
  fun setOverride(override: HolidaySeasonOverride)

  /**
   * Off holds for the current season only. The next season shows the theme again.
   */
  suspend fun setOn(on: Boolean)
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultHolidayTheme(
  private val clock: Clock,
  private val zone: () -> TimeZone,
  private val settings: SettingsRepository,
  foreground: AppForeground,
  scope: CoroutineScope,
) : HolidayTheme {
  private val automation = MutableStateFlow(false)
  private val forced = MutableStateFlow(HolidaySeasonOverride.Auto)

  // Read again on each return to the front, so a phone asleep over Jan 7 updates at once.
  @OptIn(ExperimentalCoroutinesApi::class)
  private val today: StateFlow<LocalDate> =
    foreground.arrivals
      .flatMapLatest { dates() }
      .stateIn(scope, SharingStarted.Eagerly, date())

  override val override: StateFlow<HolidaySeasonOverride> = forced

  override val season: StateFlow<Int?> =
    combine(today, forced, automation) { date, forcedTo, automated -> if (automated) null else forcedTo.seasonOn(date) }
      .stateIn(scope, SharingStarted.Eagerly, forced.value.seasonOn(today.value))

  override val shown: StateFlow<Boolean> =
    combine(season, settings.settings) { key, stored -> stored.holidayShown(key) }
      .stateIn(scope, SharingStarted.Eagerly, settings.settings.value.holidayShown(season.value))

  override fun setAutomation(on: Boolean) {
    automation.value = on
  }

  override fun setOverride(override: HolidaySeasonOverride) {
    forced.value = override
  }

  override suspend fun setOn(on: Boolean) {
    val key = season.value
    settings.update { it.copy(holidayOffFor = if (on) null else key) }
  }

  private fun date(): LocalDate = clock.now().toLocalDateTime(zone()).date

  /**
   * Emits the date now, then again at the next season boundary's local midnight, waiting at most [LongestWait].
   */
  private fun dates(): Flow<LocalDate> =
    flow {
      while (true) {
        val zone = zone()
        val now = clock.now()
        val date = now.toLocalDateTime(zone).date
        emit(date)
        val untilChange = HolidaySeason.nextChange(date).atStartOfDayIn(zone) - now
        delay(untilChange.coerceAtMost(LongestWait))
      }
    }
}
