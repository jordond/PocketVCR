package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.library.DeviceVideo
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

/**
 * A video without a date stays in the section before it, so it never starts a month.
 *
 * [known] is the sections of an earlier list. When [videos] starts with the same videos, as it does
 * after another page is read, only the videos after them are sorted into months.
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

/** Whether these sections hold the first videos of [videos], in order. */
private fun List<GridSection>.startOf(videos: List<DeviceVideo>): Boolean {
  var index = 0
  return all { section ->
    section.videos.all { video -> videos.getOrNull(index++) === video }
  }
}

private const val StartKey = "start"
private const val MonthKeyPrefix = "month-"
