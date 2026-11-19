package com.pocketvcr.ui.components

import androidx.compose.runtime.Composable
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.month_short_april
import com.pocketvcr.resources.month_short_august
import com.pocketvcr.resources.month_short_december
import com.pocketvcr.resources.month_short_february
import com.pocketvcr.resources.month_short_january
import com.pocketvcr.resources.month_short_july
import com.pocketvcr.resources.month_short_june
import com.pocketvcr.resources.month_short_march
import com.pocketvcr.resources.month_short_may
import com.pocketvcr.resources.month_short_november
import com.pocketvcr.resources.month_short_october
import com.pocketvcr.resources.month_short_september
import com.pocketvcr.resources.part_of_day_afternoon
import com.pocketvcr.resources.part_of_day_evening
import com.pocketvcr.resources.part_of_day_morning
import com.pocketvcr.resources.part_of_day_night
import com.pocketvcr.resources.tape_date
import com.pocketvcr.resources.tape_duration_minutes
import com.pocketvcr.resources.tape_duration_minutes_short
import com.pocketvcr.resources.tape_duration_seconds
import com.pocketvcr.resources.tape_duration_seconds_short
import com.pocketvcr.resources.tape_moment
import com.pocketvcr.resources.weekday_friday
import com.pocketvcr.resources.weekday_monday
import com.pocketvcr.resources.weekday_saturday
import com.pocketvcr.resources.weekday_sunday
import com.pocketvcr.resources.weekday_thursday
import com.pocketvcr.resources.weekday_tuesday
import com.pocketvcr.resources.weekday_wednesday
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private const val CounterFieldWidth = 2

/** "Aug 14, 2024" */
@Composable
internal fun TapeDate.date(): String = stringResource(Res.string.tape_date, stringResource(month.short), day, year)

/** "Wednesday evening" */
@Composable
internal fun TapeDate.moment(): String =
  stringResource(Res.string.tape_moment, stringResource(weekday.label), stringResource(partOfDay.label))

/** The tape counter as a VCR shows it, for example 0:01:24. It is the same in every language. */
internal fun Duration.toCounter(): String =
  toComponents { hours, minutes, seconds, _ ->
    val mm = minutes.toString().padStart(CounterFieldWidth, '0')
    val ss = seconds.toString().padStart(CounterFieldWidth, '0')
    "$hours:$mm:$ss"
  }

private const val ClockSecondsWidth = 2

/** A length as a list shows it, minutes and seconds: 4:05. */
internal fun Duration.clock(): String =
  toComponents { totalMinutes, seconds, _ -> "$totalMinutes:${seconds.toString().padStart(ClockSecondsWidth, '0')}" }

/** Whole minutes, or seconds for a tape shorter than one. */
@Composable
internal fun Duration.tapeLength(): String =
  if (this < 1.minutes) {
    stringResource(Res.string.tape_duration_seconds, inWholeSeconds.toInt())
  } else {
    stringResource(Res.string.tape_duration_minutes, inWholeMinutes.toInt())
  }

/** Whole minutes, or seconds for a tape shorter than one, as a spine has room for: 12m. */
@Composable
internal fun Duration.shortTapeLength(): String =
  if (this < 1.minutes) {
    stringResource(Res.string.tape_duration_seconds_short, inWholeSeconds.toInt())
  } else {
    stringResource(Res.string.tape_duration_minutes_short, inWholeMinutes.toInt())
  }

internal val Month.short: StringResource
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
