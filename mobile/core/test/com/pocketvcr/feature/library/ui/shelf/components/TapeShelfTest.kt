package com.pocketvcr.feature.library.ui.shelf.components

import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class TapeShelfTest {
  private fun tapes(count: Int): List<Tape> =
    List(count) { index ->
      Tape(
        id = TapeId("tape-$index"),
        name = null,
        parts = listOf(wholeVideo(PartId("part-$index"), VideoRef.Kept("tape-$index.mp4"), 1.minutes)),
        frame = DefaultTapeFrame,
        addedAt = Instant.parse("2026-11-18T12:00:00Z"),
        sleeve = Sleeve.next(index),
      )
    }

  @Test
  fun rows_fullAndShort_keepTheOrderWithTheLastRowShort() {
    val all = tapes(11)

    val rows = shelfRows(all, perRow = 8)

    assertEquals(listOf(8, 3), rows.map { it.size })
    assertEquals(all, rows.flatten())
  }

  @Test
  fun rows_exactlyFull_haveNoShortRow() {
    assertEquals(listOf(8, 8), shelfRows(tapes(16), perRow = 8).map { it.size })
  }

  @Test
  fun rows_emptyShelf_areNone() {
    assertTrue(shelfRows(emptyList(), perRow = 8).isEmpty())
  }

  @Test
  fun rows_noRoomForAny_stillHoldOneEach() {
    assertEquals(listOf(1, 1), shelfRows(tapes(2), perRow = 0).map { it.size })
  }

  @Test
  fun leans_onAShortLastRowWithANeighbour() {
    assertTrue(rowLeans(tapes(3), last = true, perRow = 8))
  }

  @Test
  fun leans_notOnAFullRow() {
    assertFalse(rowLeans(tapes(8), last = true, perRow = 8))
  }

  @Test
  fun leans_notOnARowThatIsNotLast() {
    assertFalse(rowLeans(tapes(3), last = false, perRow = 8))
  }

  @Test
  fun leans_notAloneWithNothingToLeanOn() {
    assertFalse(rowLeans(tapes(1), last = true, perRow = 8))
  }
}
