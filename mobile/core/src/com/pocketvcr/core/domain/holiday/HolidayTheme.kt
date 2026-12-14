package com.pocketvcr.core.domain.holiday

import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.holiday.HolidaySeason
import com.pocketvcr.core.model.holiday.HolidaySeasonOverride
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.platform.app.AppForeground
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
   * Gives the season key, or null out of season and in a UI automation run.
   */
  val season: StateFlow<Int?>

  /**
   * Stays false until the stored settings are read, so a theme turned off never shows for a moment at launch.
   */
  val shown: StateFlow<Boolean>

  val override: StateFlow<HolidaySeasonOverride>

  /**
   * Hides the theme and the Holidays group for the run, so Maestro flows and store screenshots stay the same.
   * [season] and [shown] read the change at once.
   */
  fun setAutomation(on: Boolean)

  /**
   * Forces the season for QA. Held in memory only.
   */
  fun setOverride(override: HolidaySeasonOverride)

  /**
   * Turns the theme on or off. Off holds for the current season only, and the next season shows it again.
   */
  suspend fun setOn(on: Boolean)
}

/**
 * Holds everything the theme is worked out from, so one write changes [season] and [shown] together.
 */
private data class HolidayInputs(
  val date: LocalDate,
  val forced: HolidaySeasonOverride = HolidaySeasonOverride.Auto,
  val automation: Boolean = false,
  val stored: AppSettings? = null,
) {
  val season: Int?
    get() = if (automation) null else forced.seasonOn(date)

  val shown: Boolean
    get() = stored?.holidayShown(season) ?: false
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
  private val inputs = MutableStateFlow(HolidayInputs(date()))

  override val season: StateFlow<Int?> = derived { it.season }

  override val shown: StateFlow<Boolean> = derived { it.shown }

  override val override: StateFlow<HolidaySeasonOverride> = derived { it.forced }

  init {
    // Read again on each return to the front, so a phone asleep over Jan 7 updates at once.
    @OptIn(ExperimentalCoroutinesApi::class)
    scope.launch {
      foreground.arrivals.flatMapLatest { dates() }.collect { date -> inputs.update { it.copy(date = date) } }
    }
    scope.launch {
      settings.stored()
      settings.settings.collect { stored -> inputs.update { it.copy(stored = stored) } }
    }
  }

  override fun setAutomation(on: Boolean) = inputs.update { it.copy(automation = on) }

  override fun setOverride(override: HolidaySeasonOverride) = inputs.update { it.copy(forced = override) }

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

  // Read straight from the inputs, so a value is right the moment the inputs change, with no collector between.
  @OptIn(ExperimentalForInheritanceCoroutinesApi::class)
  private fun <T> derived(read: (HolidayInputs) -> T): StateFlow<T> =
    object : StateFlow<T> {
      override val value: T get() = read(inputs.value)
      override val replayCache: List<T> get() = listOf(value)

      override suspend fun collect(collector: FlowCollector<T>): Nothing {
        inputs.map(read).distinctUntilChanged().collect(collector)
        error("A state flow does not complete")
      }
    }
}
