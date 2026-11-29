package com.pocketvcr.ui.taping

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val Batch = PrepareBatch(1)
private val Tape = TapeId("tape")

private fun parts(vararg progress: PrepareProgress) =
  progress.mapIndexed { index, step -> PreparingPart(Batch, Tape, PartId("part-$index"), step) }

class TapingCountTest {
  @Test
  fun tapingCount_nothingStarted_isTheFirstOfAll() {
    val count = tapingCount(5, 0, parts(*Array(5) { PrepareProgress.Waiting }))

    assertEquals(1, count.position)
    assertEquals(5, count.of)
    assertEquals(0, count.onTape)
    assertEquals(0f, count.fraction)
    assertEquals(TapingStep.Waiting, count.step)
  }

  @Test
  fun tapingCount_twoReadyAndTheThirdCopying_isThreeOfFiveAcrossAllOfThem() {
    val count =
      tapingCount(
        5,
        0,
        parts(
          PrepareProgress.Ready,
          PrepareProgress.Ready,
          PrepareProgress.Copying(0.5f),
          PrepareProgress.Waiting,
          PrepareProgress.Waiting,
        ),
      )

    assertEquals(3, count.position)
    assertEquals(2, count.onTape)
    assertEquals(5, count.tapeTotal)
    assertEquals(0.5f, count.fraction, 0.001f)
    assertEquals(TapingStep.Copying, count.step)
  }

  @Test
  fun tapingCount_aDownload_saysDownloadingAndFillsTheBarWithItsFraction() {
    val count = tapingCount(2, 0, parts(PrepareProgress.Ready, PrepareProgress.Downloading(0.4f)))

    assertEquals(TapingStep.Downloading, count.step)
    assertEquals(0.7f, count.fraction, 0.001f)
  }

  @Test
  fun tapingCount_aFailedVideo_isPassedOverAndCounted() {
    val count =
      tapingCount(
        4,
        0,
        parts(
          PrepareProgress.Ready,
          PrepareProgress.Failed(MediaError.Unreadable),
          PrepareProgress.Copying(0f),
          PrepareProgress.Waiting,
        ),
      )

    assertEquals(3, count.position)
    assertEquals(1, count.leftOff)
    assertEquals(1, count.onTape)
  }

  @Test
  fun tapingCount_videosThatCouldNotBeReadAtAddAreCountedWithTheFailures() {
    val count = tapingCount(3, 0, parts(PrepareProgress.Waiting), unreadable = 2)

    assertEquals(2, count.leftOff)
  }

  @Test
  fun tapingCount_aVideoThatNeededNoCopy_countsAsReady() {
    val count = tapingCount(3, 0, parts(PrepareProgress.Waiting, PrepareProgress.Waiting))

    assertEquals(1, count.onTape)
    assertEquals(2, count.position)
  }

  @Test
  fun tapingCount_ontoATape_countsWhatItHeldAndItsNewSize() {
    val count = tapingCount(2, 4, parts(PrepareProgress.Ready, PrepareProgress.Copying(0.5f)))

    assertEquals(2, count.position)
    assertEquals(5, count.onTape)
    assertEquals(6, count.tapeTotal)
  }

  @Test
  fun tapingCount_everyVideoDone_doesNotPassTheTotal() {
    val count = tapingCount(2, 0, parts(PrepareProgress.Ready, PrepareProgress.Ready))

    assertEquals(2, count.position)
    assertEquals(1f, count.fraction)
  }

  @Test
  fun flightAt_theFirstVideoFliesWithTheStageAndLaterOnesInTurn() {
    val cell =
      FlightCell(
        androidx.compose.ui.geometry
          .Rect(0f, 0f, 10f, 10f),
        picture = null,
      )
    val cells = listOf(cell, cell, cell)

    assertNull(cells.flightAt(0))
    assertEquals(cell, cells.flightAt(1))
    assertEquals(cell, cells.flightAt(2))
    assertNull(cells.flightAt(3))
    assertNull(emptyList<FlightCell>().flightAt(1))
  }

  @Test
  fun tapingCount_theTapesOwnVideoIsMadeReadyFirst_theBarAndTheLineCoverIt() {
    val own = parts(PrepareProgress.Waiting)
    val held = listOf(PreparingPart(Batch, Tape, PartId("held"), PrepareProgress.Copying(0.5f)))

    val count = tapingCount(1, 1, own, others = held)

    assertEquals(1, count.position)
    assertEquals(1, count.of)
    assertEquals(0.25f, count.fraction)
    assertEquals(TapingStep.Copying, count.step)
  }
}
