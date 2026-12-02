package com.pocketvcr.ui.trim

import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class KeptTrimTest {
  private fun part(
    from: Duration? = null,
    to: Duration? = null,
    length: Duration = 1.minutes,
  ) = TapePart(PartId("a"), VideoRef.File("a"), length, from = from, to = to, recordedAt = null, ready = true)

  @Test
  fun keptOn_theWholeVideo_isStoredUntrimmedAndMovesNeitherEnd() {
    val kept = TrimDraft.whole(1.minutes).keptOn(part())

    assertEquals(part(), kept?.part)
    assertFalse(kept!!.startMoved)
    assertFalse(kept.endMoved)
  }

  @Test
  fun keptOn_aNewStart_storesItAndSaysOnlyTheStartMoved() {
    val kept =
      TrimDraft
        .whole(1.minutes)
        .withStart(10.seconds)
        .draft
        .keptOn(part())

    assertEquals(10.seconds, kept?.part?.from)
    assertNull(kept?.part?.to)
    assertTrue(kept!!.startMoved)
    assertFalse(kept.endMoved)
  }

  @Test
  fun keptOn_aNewEnd_storesItAndSaysOnlyTheEndMoved() {
    val kept =
      TrimDraft
        .of(10.seconds, null, 1.minutes)
        .withEnd(40.seconds)
        .draft
        .keptOn(part(from = 10.seconds))

    assertEquals(10.seconds, kept?.part?.from)
    assertEquals(40.seconds, kept?.part?.to)
    assertFalse(kept!!.startMoved)
    assertTrue(kept.endMoved)
  }

  @Test
  fun keptOn_anEndPutBackAtTheVideosOwn_isStoredAsNone() {
    val kept =
      TrimDraft
        .of(null, 40.seconds, 1.minutes)
        .withEnd(1.minutes)
        .draft
        .keptOn(part(to = 40.seconds))

    assertNull(kept?.part?.to)
    assertTrue(kept!!.endMoved)
  }

  @Test
  fun keptOn_aTrimOfAVideoShorterThanTheShortestPart_isNull() {
    val short = TapeLimits.ShortestPart - FrameGrid.Frame
    val draft = TrimDraft(FrameGrid.Frame, short, short)

    assertNull(draft.keptOn(part(length = short)))
  }
}
