package com.pocketvcr.feature.library.ui.contents

import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.model.tape.MostZoom
import com.pocketvcr.core.model.tape.NoZoom
import kotlin.test.Test
import kotlin.test.assertEquals

private const val Wide = 16f / 9f
private const val Tube = 4f / 3f
private const val Tolerance = 0.0001f

class PictureCutTest {
  private fun assertRect(
    expected: Rect,
    actual: Rect,
  ) {
    assertEquals(expected.left, actual.left, Tolerance)
    assertEquals(expected.top, actual.top, Tolerance)
    assertEquals(expected.right, actual.right, Tolerance)
    assertEquals(expected.bottom, actual.bottom, Tolerance)
  }

  @Test
  fun region_aWidePictureCutToTheTube_isItsMiddleAtFullHeight() {
    assertRect(Rect(0.125f, 0f, 0.875f, 1f), PictureCut().region(Wide, Tube))
  }

  @Test
  fun region_zoomedInItsOwnShape_isThatManyTimesSmallerAtItsPlace() {
    val cut = PictureCut(zoom = 2f, at = 0f, across = 1f)

    assertRect(Rect(0f, 0.5f, 0.5f, 1f), cut.region(Wide, Wide))
  }

  @Test
  fun region_anUprightPictureCutWide_takesAtDownIt() {
    val cut = PictureCut(zoom = 2f, at = 1f, across = 0f)

    val region = cut.region(1f / Wide, Wide)

    assertEquals(0f, region.left, Tolerance)
    assertEquals(1f, region.bottom, Tolerance)
  }

  @Test
  fun slid_followsTheFingerAndStopsAtTheEdge() {
    val cut = PictureCut(zoom = 2f)

    val right = cut.slid(dx = 0.25f, dy = 0f, picture = Wide, shape = Wide)
    val far = cut.slid(dx = 5f, dy = -5f, picture = Wide, shape = Wide)

    assertEquals(0.25f, right.at, Tolerance)
    assertEquals(cut.across, right.across, Tolerance)
    assertEquals(0f, far.at, Tolerance)
    assertEquals(1f, far.across, Tolerance)
  }

  @Test
  fun slid_theWayThePictureFillsTheShape_keepsItsPlace() {
    val cut = PictureCut(at = 0.25f, across = 0.75f)

    val moved = cut.slid(dx = 0.2f, dy = 0.2f, picture = Wide, shape = Tube)

    assertEquals(0.75f, moved.across, Tolerance)
    assertEquals(0f, moved.at, Tolerance)
  }

  @Test
  fun zoomedBy_staysBetweenNoZoomAndTheMost() {
    assertEquals(MostZoom, PictureCut(zoom = 2f).zoomedBy(4f).zoom)
    assertEquals(NoZoom, PictureCut(zoom = 2f).zoomedBy(0.1f).zoom)
  }
}
