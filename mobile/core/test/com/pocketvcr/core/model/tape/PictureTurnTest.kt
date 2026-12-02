package com.pocketvcr.core.model.tape

import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PictureTurnTest {
  @Test
  fun turned_fourTimes_isBackWhereItStarted() {
    val once = PictureTurn.None.turned()

    assertEquals(PictureTurn(quarters = 1), once)
    assertEquals(PictureTurn.None, once.turned().turned().turned())
  }

  @Test
  fun turned_aMirroredPicture_storesTheTurnTheOtherWay() {
    val mirrored = PictureTurn.None.flipped()

    assertEquals(PictureTurn(quarters = 3, mirrored = true), mirrored.turned())
    assertEquals(
      mirrored,
      mirrored
        .turned()
        .turned()
        .turned()
        .turned(),
    )
  }

  @Test
  fun flipped_twice_isBackWhereItStarted() {
    val turned = PictureTurn(quarters = 1)

    assertEquals(PictureTurn(quarters = 1, mirrored = true), turned.flipped())
    assertEquals(turned, turned.flipped().flipped())
  }

  @Test
  fun of_aPictureOnItsSide_swapsItsSides() {
    val size = IntSize(1920, 1080)

    assertTrue(PictureTurn(quarters = 1).sideways)
    assertEquals(IntSize(1080, 1920), PictureTurn(quarters = 3).of(size))
    assertFalse(PictureTurn(quarters = 2).sideways)
    assertEquals(size, PictureTurn(quarters = 2, mirrored = true).of(size))
  }

  @Test
  fun stored_anyWholeNumberOfQuarters_isTheTurnItComesTo() {
    assertEquals(PictureTurn(quarters = 1), PictureTurn.stored(5, mirrored = false))
    assertEquals(PictureTurn(quarters = 3, mirrored = true), PictureTurn.stored(-1, mirrored = true))
    assertFailsWith<IllegalArgumentException> { PictureTurn(quarters = 4) }
  }
}
