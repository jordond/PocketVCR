package app.bekindrewind.feature.library.ui

import androidx.compose.runtime.Immutable
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal enum class PartOfDay(
  val firstHour: Int,
) {
  Morning(5),
  Afternoon(12),
  Evening(17),
  Night(21),
}

/** What a sleeve says about when its tape was made, before it is put into words. */
@Immutable
internal data class TapeDate(
  val month: Month,
  val day: Int,
  val year: Int,
  val weekday: DayOfWeek,
  val partOfDay: PartOfDay,
)

internal fun Instant.toTapeDate(zone: TimeZone): TapeDate {
  val local = toLocalDateTime(zone)
  return TapeDate(
    month = local.month,
    day = local.day,
    year = local.year,
    weekday = local.dayOfWeek,
    partOfDay = PartOfDay.entries.lastOrNull { local.hour >= it.firstHour } ?: PartOfDay.Night,
  )
}
