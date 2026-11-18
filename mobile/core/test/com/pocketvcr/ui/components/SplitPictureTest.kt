package com.pocketvcr.ui.components

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SplitPictureTest {
  @Test
  fun croppedTo_aWiderImage_isCutAtTheSides() {
    assertEquals(IntSize(120, 90), croppedTo(Size(400f, 300f), IntSize(160, 90)))
  }

  @Test
  fun croppedTo_anAreaWithNoSize_isNothing() {
    assertNull(croppedTo(Size.Zero, IntSize(160, 90)))
    assertNull(croppedTo(Size(400f, 0f), IntSize(160, 90)))
  }

  @Test
  fun croppedTo_anImageWithNoSize_isNothing() {
    assertNull(croppedTo(Size(400f, 300f), IntSize.Zero))
  }
}
