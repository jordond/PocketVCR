package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.library.DeviceVideo
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Immutable
internal data class MonthOf(
  val year: Int,
  val month: Month,
)

/**
 * Has no heading for the first section when the newest videos carry no date.
 */
@Immutable
internal data class GridSection(
  val key: String,
  val month: MonthOf?,
  val videos: List<DeviceVideo>,
)

/**
 * Keeps a video without a date in the section before it, so it never starts a month. When [videos]
 * starts with the videos of [known], as after another page is read, only the rest are sorted.
 */
internal fun gridSections(
  videos: List<DeviceVideo>,
  zone: TimeZone,
  known: List<GridSection> = emptyList(),
): List<GridSection> {
  val kept = if (known.startOf(videos)) known else emptyList()
  val last = kept.lastOrNull()
  val sections = kept.dropLast(1).toMutableList()
  var key = last?.key ?: StartKey
  var month: MonthOf? = last?.month
  var run = last?.videos.orEmpty().toMutableList()
  videos.drop(kept.sumOf { it.videos.size }).forEach { video ->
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

private fun List<GridSection>.startOf(videos: List<DeviceVideo>): Boolean {
  var index = 0
  return all { section ->
    section.videos.all { video -> videos.getOrNull(index++) === video }
  }
}

private const val StartKey = "start"
private const val MonthKeyPrefix = "month-"
