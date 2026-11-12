package app.bekindrewind.feature.library.ui

import androidx.compose.runtime.Composable
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.month_short_april
import app.bekindrewind.resources.month_short_august
import app.bekindrewind.resources.month_short_december
import app.bekindrewind.resources.month_short_february
import app.bekindrewind.resources.month_short_january
import app.bekindrewind.resources.month_short_july
import app.bekindrewind.resources.month_short_june
import app.bekindrewind.resources.month_short_march
import app.bekindrewind.resources.month_short_may
import app.bekindrewind.resources.month_short_november
import app.bekindrewind.resources.month_short_october
import app.bekindrewind.resources.month_short_september
import app.bekindrewind.resources.part_of_day_afternoon
import app.bekindrewind.resources.part_of_day_evening
import app.bekindrewind.resources.part_of_day_morning
import app.bekindrewind.resources.part_of_day_night
import app.bekindrewind.resources.tape_date
import app.bekindrewind.resources.tape_duration_minutes
import app.bekindrewind.resources.tape_duration_seconds
import app.bekindrewind.resources.tape_moment
import app.bekindrewind.resources.weekday_friday
import app.bekindrewind.resources.weekday_monday
import app.bekindrewind.resources.weekday_saturday
import app.bekindrewind.resources.weekday_sunday
import app.bekindrewind.resources.weekday_thursday
import app.bekindrewind.resources.weekday_tuesday
import app.bekindrewind.resources.weekday_wednesday
import app.bekindrewind.ui.theme.SleeveColor
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** "Aug 14, 2024" */
@Composable
internal fun TapeDate.date(): String = stringResource(Res.string.tape_date, stringResource(month.short), day, year)

/** "Wednesday evening" */
@Composable
internal fun TapeDate.moment(): String =
  stringResource(Res.string.tape_moment, stringResource(weekday.label), stringResource(partOfDay.label))

/** Whole minutes, or seconds for a tape shorter than one. */
@Composable
internal fun Duration.tapeLength(): String =
  if (this < 1.minutes) {
    stringResource(Res.string.tape_duration_seconds, inWholeSeconds.toInt())
  } else {
    stringResource(Res.string.tape_duration_minutes, inWholeMinutes.toInt())
  }

/**
 * Sleeve colours are handed out in rotation in the order tapes were added. [position] counts from
 * the newest of [count] tapes, so a new tape does not change the colour of the ones under it.
 */
internal fun sleeveColorAt(
  position: Int,
  count: Int,
): SleeveColor = SleeveColor.entries[(count - 1 - position).mod(SleeveColor.entries.size)]

private val Month.short: StringResource
  get() =
    when (this) {
      Month.JANUARY -> Res.string.month_short_january
      Month.FEBRUARY -> Res.string.month_short_february
      Month.MARCH -> Res.string.month_short_march
      Month.APRIL -> Res.string.month_short_april
      Month.MAY -> Res.string.month_short_may
      Month.JUNE -> Res.string.month_short_june
      Month.JULY -> Res.string.month_short_july
      Month.AUGUST -> Res.string.month_short_august
      Month.SEPTEMBER -> Res.string.month_short_september
      Month.OCTOBER -> Res.string.month_short_october
      Month.NOVEMBER -> Res.string.month_short_november
      Month.DECEMBER -> Res.string.month_short_december
    }

private val DayOfWeek.label: StringResource
  get() =
    when (this) {
      DayOfWeek.MONDAY -> Res.string.weekday_monday
      DayOfWeek.TUESDAY -> Res.string.weekday_tuesday
      DayOfWeek.WEDNESDAY -> Res.string.weekday_wednesday
      DayOfWeek.THURSDAY -> Res.string.weekday_thursday
      DayOfWeek.FRIDAY -> Res.string.weekday_friday
      DayOfWeek.SATURDAY -> Res.string.weekday_saturday
      DayOfWeek.SUNDAY -> Res.string.weekday_sunday
    }

private val PartOfDay.label: StringResource
  get() =
    when (this) {
      PartOfDay.Morning -> Res.string.part_of_day_morning
      PartOfDay.Afternoon -> Res.string.part_of_day_afternoon
      PartOfDay.Evening -> Res.string.part_of_day_evening
      PartOfDay.Night -> Res.string.part_of_day_night
    }
