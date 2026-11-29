package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

class LabelSizeTest {
  @Test
  fun labelHeightPx_widescreenVideo_isTheSlotsHeight() {
    assertEquals(360, labelHeightPx(IntSize(1920, 1080)))
  }

  @Test
  fun labelHeightPx_fourByThreeVideo_isTheSlotsHeight() {
    assertEquals(360, labelHeightPx(IntSize(640, 480)))
  }

  @Test
  fun labelHeightPx_verticalVideo_isHighEnoughToFillTheSlotsWidth() {
    assertEquals(854, labelHeightPx(IntSize(1080, 1920)))
  }

  @Test
  fun labelHeightPx_squareVideo_isTheSlotsWidth() {
    assertEquals(480, labelHeightPx(IntSize(1080, 1080)))
  }

  @Test
  fun labelHeightPx_videoWithNoWidth_isTheSlotsHeight() {
    assertEquals(360, labelHeightPx(IntSize(0, 1080)))
  }
}
