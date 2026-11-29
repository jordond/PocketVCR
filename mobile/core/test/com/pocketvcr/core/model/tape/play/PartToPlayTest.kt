package com.pocketvcr.core.model.tape.play

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.time.Duration.Companion.minutes

private val Part = wholeVideo(PartId("p"), VideoRef.File("a.mp4"), 1.minutes)
private val Copy = VideoRef.File("copy.mp4")

class PartToPlayTest {
  @Test
  fun equals_twoMadeFromTheSameParts_areEqual() {
    assertEquals(PartToPlay.original(Part), PartToPlay.original(Part))
    assertEquals(
      PartToPlay.copy(Part, Copy, IntSize(1920, 1080), 1.minutes),
      PartToPlay.copy(Part, Copy, IntSize(1920, 1080), 1.minutes),
    )
  }

  @Test
  fun equals_theOriginalAndItsCopy_differ() {
    assertNotEquals(PartToPlay.original(Part), PartToPlay.copy(Part, Copy, null, 1.minutes))
  }
}
