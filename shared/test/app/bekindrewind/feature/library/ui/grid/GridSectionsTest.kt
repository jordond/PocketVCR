package app.bekindrewind.feature.library.ui.grid

import app.bekindrewind.core.domain.library.DeviceVideo
import app.bekindrewind.core.domain.library.DeviceVideoId
import app.bekindrewind.core.domain.tape.VideoRef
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
}
