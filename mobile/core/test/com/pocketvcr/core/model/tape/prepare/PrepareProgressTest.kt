package com.pocketvcr.core.model.tape.prepare

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PrepareProgressTest {
  @Test
  fun fractionDone_aCopyUnderWay_isItsFraction() {
    assertEquals(0.4f, PrepareProgress.Copying(0.4f).fractionDone)
    assertEquals(0.7f, PrepareProgress.Downloading(0.7f).fractionDone)
  }

  @Test
  fun fractionDone_ready_isOne() {
    assertEquals(1f, PrepareProgress.Ready.fractionDone)
  }

  @Test
  fun unmade_isEverythingButReady_andAStoppedOneIsNotInFlight() {
    assertFalse(PrepareProgress.Stopped.inFlight)
    assertTrue(PrepareProgress.Stopped.unmade)
    assertTrue(PrepareProgress.Waiting.unmade)
    assertFalse(PrepareProgress.Ready.unmade)
    assertTrue(PrepareProgress.Failed(MediaError.NoSpace).unmade)
    assertNull(PrepareProgress.Stopped.fractionDone)
  }

  @Test
  fun unmadeOn_countsTheVideosThatWereStoppedOrFailedOnTheirOwnTapeOnly() {
    val queue =
      listOf(
        PreparingPart(PrepareBatch(1), TapeId("t"), PartId("a"), PrepareProgress.Stopped),
        PreparingPart(PrepareBatch(1), TapeId("t"), PartId("b"), PrepareProgress.Failed(MediaError.NoSpace)),
        PreparingPart(PrepareBatch(2), TapeId("u"), PartId("c"), PrepareProgress.Stopped),
      )

    assertEquals(setOf(PartId("a"), PartId("b")), queue.unmadeOn(TapeId("t")))
  }

  @Test
  fun fractionDone_waitingOrFailed_isNull() {
    assertNull(PrepareProgress.Waiting.fractionDone)
    assertNull(PrepareProgress.Failed(MediaError.NoSpace).fractionDone)
  }
}
