package com.pocketvcr.core.model.tape.video

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.prepare.needsCopy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class VideoInfoTest {
  private fun info(
    width: Int,
    height: Int,
  ) = VideoInfo(duration = 10.seconds, displaySize = IntSize(width, height), frameRate = 30f)

  @Test
  fun needsCopy_upTo1080pEitherWayUp_isFalse() {
    assertFalse(info(1920, 1080).needsCopy)
    assertFalse(info(1080, 1920).needsCopy)
    assertFalse(info(1280, 720).needsCopy)
  }

  @Test
  fun needsCopy_shortSideAbove1080_isTrue() {
    assertTrue(info(3840, 2160).needsCopy)
    assertTrue(info(2160, 3840).needsCopy)
    assertTrue(info(1920, 1088).needsCopy)
  }

  @Test
  fun copyHeightPx_wideVideo_is1080() {
    assertEquals(1080, info(3840, 2160).copyHeightPx)
  }

  @Test
  fun copyHeightPx_tallVideo_keepsTheShortSideAt1080() {
    assertEquals(1920, info(2160, 3840).copyHeightPx)
  }

  @Test
  fun copyHeightPx_squareVideo_is1080() {
    assertEquals(1080, info(2160, 2160).copyHeightPx)
  }
}
