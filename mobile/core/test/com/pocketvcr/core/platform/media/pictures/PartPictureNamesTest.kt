package com.pocketvcr.core.platform.media.pictures

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class PartPictureNamesTest {
  private val whole = wholeVideo(PartId("tape-0"), VideoRef.File("a.mp4"), 1.minutes)

  @Test
  fun of_aTrimThatMovesTheMoment_isAnotherName() {
    val trimmed = whole.copy(from = 20.seconds)

    assertNotEquals(PartPictureNames.of(whole), PartPictureNames.of(trimmed))
  }

  @Test
  fun of_aTurnedOrMirroredPicture_isAnotherNameOfTheSamePart() {
    val names =
      listOf(
        whole,
        whole.copy(turn = PictureTurn(quarters = 1)),
        whole.copy(turn = PictureTurn(quarters = 1, mirrored = true)),
        whole.copy(turn = PictureTurn(mirrored = true)),
      ).map(PartPictureNames::of)

    assertEquals(names.size, names.toSet().size)
    assertTrue(names.all { PartPictureNames.isOf(it, whole.id) })
  }

  @Test
  fun of_theSameMoment_isTheSameName() {
    assertEquals(PartPictureNames.of(whole), PartPictureNames.of(whole.copy(ready = false)))
  }

  @Test
  fun isOf_everyMomentOfThePartAndNoOtherPart_isMatched() {
    val trimmed = whole.copy(from = 20.seconds)

    assertTrue(PartPictureNames.isOf(PartPictureNames.of(whole), whole.id))
    assertTrue(PartPictureNames.isOf(PartPictureNames.of(trimmed), whole.id))
    assertFalse(PartPictureNames.isOf(PartPictureNames.of(whole), PartId("tape")))
  }

  @Test
  fun partOf_aStoredName_givesItsPartWhateverTheIdHolds() {
    assertEquals(whole.id, PartPictureNames.partOf(PartPictureNames.of(whole)))
    assertNull(PartPictureNames.partOf("stray.txt"))
    assertNull(PartPictureNames.partOf("tape-0.jpg"))
  }
}
