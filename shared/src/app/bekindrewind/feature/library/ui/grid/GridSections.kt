package app.bekindrewind.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.library.DeviceVideo
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Immutable
internal data class MonthOf(
  val year: Int,
  val month: Month,
)

/** The videos under one month heading. The first section has no heading when the newest videos carry no date. */
@Immutable
internal data class GridSection(
  val key: String,
  val month: MonthOf?,
  val videos: List<DeviceVideo>,
)

/** A video without a date stays in the section before it, so it never starts a month. */
internal fun gridSections(
  videos: List<DeviceVideo>,
  zone: TimeZone,
): List<GridSection> {
  val sections = mutableListOf<GridSection>()
  var key = StartKey
  var month: MonthOf? = null
  var run = mutableListOf<DeviceVideo>()
  videos.forEach { video ->
    val local = video.recordedAt?.toLocalDateTime(zone)?.let { MonthOf(it.year, it.month) }
    if (local != null && local != month) {
      if (run.isNotEmpty()) sections += GridSection(key, month, run)
      run = mutableListOf()
      key = "$MonthKeyPrefix${video.id.value}"
      month = local
    }
    run += video
  }
  if (run.isNotEmpty()) sections += GridSection(key, month, run)
  return sections
}

private const val StartKey = "start"
private const val MonthKeyPrefix = "month-"
