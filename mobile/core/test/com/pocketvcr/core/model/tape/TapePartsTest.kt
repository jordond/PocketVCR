package com.pocketvcr.core.model.tape

import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private fun part(
  id: String,
  sourceLength: Duration,
  from: Duration? = null,
  to: Duration? = null,
  ready: Boolean = true,
) = TapePart(PartId(id), VideoRef.File(id), sourceLength, from, to, recordedAt = null, ready = ready)

private val Parts =
  listOf(
    part("a", 30.seconds),
    part("b", 10.minutes, from = 1.minutes, to = 1.minutes + 20.seconds),
    part("c", 10.seconds),
  )

class TapePartsTest {
  @Test
  fun runtime_isTheSumOfTheTrimmedLengths() {
    assertEquals(1.minutes, Parts.runtime())
  }

  @Test
  fun runtime_ofNoParts_isZero() {
    assertEquals(Duration.ZERO, emptyList<TapePart>().runtime())
  }

  @Test
  fun marks_areWhereEachPartStartsOnTheTape() {
    assertEquals(listOf(0.seconds, 30.seconds, 50.seconds), Parts.marks())
  }

  @Test
  fun playable_leavesOutPartsThatAreMissingAndPartsNotReady() {
    val tape =
      Tape(
        id = TapeId("t"),
        name = null,
        parts = Parts + part("d", 5.seconds, ready = false),
        frame = DefaultTapeFrame,
        addedAt = Instant.fromEpochSeconds(0),
        sleeve = Sleeve.Magenta,
      )

    assertEquals(listOf(PartId("a"), PartId("c")), tape.playable(setOf(PartId("b"))).map { it.id })
  }

  @Test
  fun soleVideo_ofATapeOfSeveral_isNull() {
    assertEquals(null, tape(VideoRef.File("a"), VideoRef.File("b")).soleVideo)
    assertEquals(VideoRef.File("a"), tape(VideoRef.File("a")).soleVideo)
  }

  @Test
  fun marks_ofUntrimmedPartsWithOffGridSourceLengths_areOnTheGridAndRuntimeIsTheSumOfFrames() {
    val parts =
      listOf(
        part("a", 10.seconds + 20.milliseconds),
        part("b", 5.seconds + 50.milliseconds),
        part("c", 7.seconds + 999.milliseconds),
      )
    val frames = parts.map { FrameGrid.frameCount(it.length) }

    assertEquals(listOf(300L, 151L, 240L), frames)
    parts.marks().forEachIndexed { index, mark ->
      assertEquals(frames.take(index).sum(), FrameGrid.frameCount(mark))
      assertEquals(mark, FrameGrid.snap(mark))
    }
    assertEquals(frames.sum(), FrameGrid.frameCount(parts.runtime()))
  }
}
