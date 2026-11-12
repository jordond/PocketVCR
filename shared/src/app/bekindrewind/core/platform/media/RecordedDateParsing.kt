package app.bekindrewind.core.platform.media

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import kotlin.time.Instant

private const val CompactLength = 15
private const val CompactSeparatorAt = 8
private const val MiddayHour = 12

internal val QuickTimeEpochEnd = LocalDate(1905, 1, 1).atStartOfDayIn(TimeZone.UTC)

/**
 * Reads a container's date text, as Android's `METADATA_KEY_DATE` gives it: `yyyyMMdd'T'HHmmss.SSS'Z'`
 * or `yyyy MM dd`, in UTC. A day alone is taken as midday, so it is the same day in every time zone. Null for anything else, and for 1904, which is a QuickTime date that was
 * never set.
 */
internal fun parseRecordedDate(text: String?): Instant? {
  val value = text?.trim().orEmpty()
  val instant =
    try {
      parseCompact(value) ?: parseDayOnly(value)
    } catch (_: IllegalArgumentException) {
      null
    }
  return instant?.takeUnless { it < QuickTimeEpochEnd }
}

private fun parseCompact(value: String): Instant? {
  if (value.length < CompactLength || value[CompactSeparatorAt] != 'T') return null
  val parts = listOf(0..3, 4..5, 6..7, 9..10, 11..12, 13..14).map { value.substring(it).toIntOrNull() ?: return null }
  return LocalDateTime(parts[0], parts[1], parts[2], parts[3], parts[4], parts[5]).toInstant(TimeZone.UTC)
}

private fun parseDayOnly(value: String): Instant? {
  val parts = value.split(' ', '-').map { it.toIntOrNull() ?: return null }
  if (parts.size != 3) return null
  return LocalDateTime(LocalDate(parts[0], parts[1], parts[2]), LocalTime(MiddayHour, 0)).toInstant(TimeZone.UTC)
}
