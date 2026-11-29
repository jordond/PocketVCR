package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class GridSectionsTest {
  private fun video(
    name: String,
    recordedAt: String?,
  ) = DeviceVideo(DeviceVideoId(name), VideoRef.Uri(name), 1.minutes, recordedAt?.let(Instant::parse))

  @Test
  fun gridSections_acrossMonths_startsASectionWhereTheMonthChanges() {
    val sections =
      gridSections(
        listOf(
          video("a", "2024-08-20T10:00:00Z"),
          video("b", "2024-08-02T10:00:00Z"),
          video("c", "2024-07-30T10:00:00Z"),
        ),
        TimeZone.UTC,
      )

    assertEquals(listOf(MonthOf(2024, Month.AUGUST), MonthOf(2024, Month.JULY)), sections.map { it.month })
    assertEquals(listOf(2, 1), sections.map { it.videos.size })
  }

  @Test
  fun gridSections_withAnUndatedVideo_keepsItInTheSectionBefore() {
    val sections =
      gridSections(
        listOf(video("a", "2024-08-20T10:00:00Z"), video("b", null), video("c", "2024-08-01T10:00:00Z")),
        TimeZone.UTC,
      )

    assertEquals(1, sections.size)
    assertEquals(3, sections.single().videos.size)
  }

  @Test
  fun gridSections_withUndatedVideosFirst_givesThemNoHeading() {
    val sections = gridSections(listOf(video("a", null), video("b", "2024-08-01T10:00:00Z")), TimeZone.UTC)

    assertEquals(listOf(null, MonthOf(2024, Month.AUGUST)), sections.map { it.month })
  }

  @Test
  fun gridSections_withAnotherPage_givesTheSameSectionsAsSortingEveryVideo() {
    val first = listOf(video("a", "2024-08-20T10:00:00Z"), video("b", "2024-08-02T10:00:00Z"))
    val all = first + listOf(video("c", "2024-08-01T10:00:00Z"), video("d", null), video("e", "2024-07-30T10:00:00Z"))

    val grown = gridSections(all, TimeZone.UTC, known = gridSections(first, TimeZone.UTC))

    assertEquals(gridSections(all, TimeZone.UTC), grown)
    assertEquals(listOf(4, 1), grown.map { it.videos.size })
  }

  @Test
  fun gridSections_withOtherVideosThanBefore_sortsEveryVideo() {
    val before = gridSections(listOf(video("a", "2024-08-20T10:00:00Z")), TimeZone.UTC)
    val now = listOf(video("b", "2024-07-30T10:00:00Z"))

    assertEquals(gridSections(now, TimeZone.UTC), gridSections(now, TimeZone.UTC, known = before))
  }
}
