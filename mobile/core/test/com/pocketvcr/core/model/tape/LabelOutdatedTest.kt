package com.pocketvcr.core.model.tape

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class LabelOutdatedTest {
  private val two = tape(VideoRef.File("a.mp4"), VideoRef.File("b.mp4"))

  private fun Tape.labelledFrom(part: TapePart) = copy(labelOrigin = part.asLabelOrigin())

  @Test
  fun labelOutdated_noPictureYet_isFalse() {
    assertFalse(two.labelOutdated)
  }

  @Test
  fun labelOutdated_pictureOfTheFirstVideo_isFalse() {
    assertFalse(two.labelledFrom(two.parts[0]).labelOutdated)
  }

  @Test
  fun labelOutdated_anotherVideoIsFirst_isTrue() {
    val labelled = two.labelledFrom(two.parts[0])

    assertTrue(labelled.copy(parts = labelled.parts.reversed()).labelOutdated)
  }

  @Test
  fun labelOutdated_firstVideosStartMoved_isTrue() {
    val labelled = two.labelledFrom(two.parts[0])
    val cut = labelled.parts[0].copy(from = 10.seconds)

    assertTrue(labelled.copy(parts = listOf(cut, labelled.parts[1])).labelOutdated)
  }

  @Test
  fun labelOutdated_firstVideoTurned_isTrue() {
    val labelled = two.labelledFrom(two.parts[0])
    val turned = labelled.parts[0].copy(turn = PictureTurn(quarters = 1))

    assertTrue(labelled.copy(parts = listOf(turned, labelled.parts[1])).labelOutdated)
  }

  @Test
  fun labelOutdated_firstVideosEndCut_isFalse() {
    val labelled = two.labelledFrom(two.parts[0])
    val cut = labelled.parts[0].copy(to = 10.seconds)

    assertFalse(labelled.copy(parts = listOf(cut, labelled.parts[1])).labelOutdated)
  }
}
