package com.pocketvcr.ui.taping

import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private val Tape = TapeId("tape-1")
private val Guess = SleevePrint("Aug 14, 2024", "3:30 pm", "2 min", SleeveColor.Teal, picture = null)
private val Printed = SleevePrint("Aug 14, 2024", "3:31 pm", "2 min", SleeveColor.Magenta, picture = null)
private val Cell = Rect(10f, 20f, 110f, 120f)

private fun origin(print: SleevePrint = Printed) =
  SleeveOrigin(sleeve = Rect(20f, 176f, 146f, 416f), cassette = Rect(63f, 184f, 186f, 408f), print = print)

class TapingSessionTest {
  private val session = TapingSession()

  private fun runTo(stage: TapingStage) {
    session.begin(Guess, Cell)
    session.stageEnded(TapingStage.Printing)
    if (stage == TapingStage.Rolling) return
    session.taped(Tape)
    session.stageEnded(TapingStage.Rolling)
    if (stage == TapingStage.Sleeving) return
    session.land(Tape, origin())
    session.stageEnded(TapingStage.Sleeving)
    if (stage == TapingStage.Shelving) return
    session.stageEnded(TapingStage.Shelving)
  }

  @Test
  fun begin_startsAtPrintingAndShows() {
    session.begin(Guess, Cell)

    assertEquals(TapingRun(TapingStage.Printing, Guess, Cell), session.run)
    assertTrue(session.showing)
  }

  @Test
  fun rolling_holdsUntilTheTapeIsMade() {
    session.begin(Guess, Cell)
    session.stageEnded(TapingStage.Printing)
    session.stageEnded(TapingStage.Rolling)
    assertEquals(TapingStage.Rolling, session.run?.stage)

    session.taped(Tape)

    assertEquals(TapingStage.Sleeving, session.run?.stage)
    assertEquals(Tape, session.run?.tape)
  }

  @Test
  fun rolling_withTheTapeMadeEarly_stillRunsItsLength() {
    session.begin(Guess, Cell)
    session.stageEnded(TapingStage.Printing)
    session.taped(Tape)
    assertEquals(TapingStage.Rolling, session.run?.stage)

    session.stageEnded(TapingStage.Rolling)

    assertEquals(TapingStage.Sleeving, session.run?.stage)
  }

  @Test
  fun sleeving_holdsUntilTheShelfSaysWhereTheSleeveLands() {
    runTo(TapingStage.Sleeving)
    session.stageEnded(TapingStage.Sleeving)
    assertEquals(TapingStage.Sleeving, session.run?.stage)

    session.land(Tape, origin())

    assertEquals(TapingStage.Shelving, session.run?.stage)
    assertEquals(origin(), session.run?.landing)
  }

  @Test
  fun sleeving_whenTheShelfNeverSays_goesOnWithoutAPlace() {
    runTo(TapingStage.Sleeving)
    session.stageEnded(TapingStage.Sleeving)

    session.goUnplaced()

    assertEquals(TapingStage.Shelving, session.run?.stage)
    assertNull(session.run?.landing)
  }

  @Test
  fun land_takesTheShelfsPrintAndKeepsThePictureItCarried() {
    val carried = BlankImageBitmap()
    session.begin(Guess.copy(picture = carried), Cell)
    session.taped(Tape)

    session.land(Tape, origin(Printed.copy(picture = BlankImageBitmap())))

    assertEquals(Printed.name, session.run?.print?.name)
    assertEquals(Printed.sleeveColor, session.run?.print?.sleeveColor)
    assertSame(carried, session.run?.print?.picture)
  }

  @Test
  fun land_forAnotherTape_isIgnored() {
    runTo(TapingStage.Sleeving)

    session.land(TapeId("other"), origin())

    assertNull(session.run?.landing)
  }

  @Test
  fun landedEnd_leavesTheTapeOnTheShelfWithNothingToPlay() {
    runTo(TapingStage.Landed)
    assertTrue(session.showing)

    session.stageEnded(TapingStage.Landed)

    assertNull(session.run)
    assertNull(session.requested)
    assertFalse(session.showing)
  }

  @Test
  fun taped_afterTheRunEnded_asksTheShelfToTapeIt() {
    runTo(TapingStage.Landed)
    session.stageEnded(TapingStage.Landed)

    session.taped(TapeId("tape-2"))

    assertEquals(TapeId("tape-2"), session.requested)
    assertNull(session.run)
  }

  @Test
  fun stageEnded_forAStageThatIsOver_isIgnored() {
    runTo(TapingStage.Shelving)

    session.stageEnded(TapingStage.Rolling)

    assertEquals(TapingStage.Shelving, session.run?.stage)
  }

  @Test
  fun skip_beforeTheTapeIsMade_doesNothing() {
    runTo(TapingStage.Rolling)

    session.skip()

    assertEquals(TapingStage.Rolling, session.run?.stage)
    assertTrue(session.showing)
  }

  @Test
  fun skip_onceTheTapeIsMade_leavesItOnTheShelf() {
    runTo(TapingStage.Sleeving)

    session.skip()

    assertNull(session.run)
    assertNull(session.requested)
    assertFalse(session.showing)
  }

  @Test
  fun rewind_anUnreadableVideo_playsBackwardsAndHoldsItsStage() {
    runTo(TapingStage.Rolling)

    session.rewind()
    session.stageEnded(TapingStage.Rolling)

    assertEquals(true, session.run?.rewinding)
    assertEquals(TapingStage.Rolling, session.run?.stage)
  }

  @Test
  fun rewind_onceTheTapeIsMade_doesNothing() {
    runTo(TapingStage.Sleeving)

    session.rewind()

    assertEquals(false, session.run?.rewinding)
  }

  @Test
  fun taped_withNoRun_asksTheShelfAndBeginClearsTheAsk() {
    session.taped(Tape)
    assertEquals(Tape, session.requested)
    assertNull(session.run)

    session.begin(Printed, cell = null, tape = Tape)

    assertNull(session.requested)
    assertEquals(Tape, session.run?.tape)
  }

  @Test
  fun accept_dropsTheAsk() {
    session.taped(Tape)

    session.accept()

    assertNull(session.requested)
  }

  @Test
  fun clear_dropsTheRun() {
    runTo(TapingStage.Sleeving)

    session.clear()

    assertNull(session.run)
    assertFalse(session.showing)
  }

  private val severalRun =
    SeveralRun(
      count = TapingCount(1, 3, 0, 3, 0f, TapingStep.Waiting, 0),
      videos = 3,
      onto = null,
      cells = listOf(FlightCell(Cell, picture = null)),
      actions = SeveralActions(cancel = {}, keepBrowsing = {}),
    )

  @Test
  fun picture_readAfterTheTapingOfSeveralBegan_isPrintedOnASleeveThatHasNone() {
    val picture = BlankImageBitmap()
    session.beginMany(Guess, Cell, severalRun)

    session.picture(picture)
    session.picture(BlankImageBitmap())

    assertSame(picture, session.run?.print?.picture)
    assertEquals(Guess.name, session.run?.print?.name)
  }

  @Test
  fun picture_onASleeveThatCarriedOneFromItsCell_keepsTheCellsPicture() {
    val carried = BlankImageBitmap()
    session.beginMany(Guess.copy(picture = carried), Cell, severalRun)

    session.picture(BlankImageBitmap())

    assertSame(carried, session.run?.print?.picture)
  }

  @Test
  fun beginMany_holdsAtRollingWhileTheVideosAreMadeReady() {
    session.beginMany(Guess, Cell, severalRun)
    session.stageEnded(TapingStage.Printing)
    session.stageEnded(TapingStage.Rolling)

    assertEquals(TapingStage.Rolling, session.run?.stage)
    assertTrue(session.run?.several != null)
  }

  @Test
  fun progress_updatesTheCountOfTheRunningTaping() {
    session.beginMany(Guess, Cell, severalRun)
    val moved = TapingCount(2, 3, 1, 3, 0.4f, TapingStep.Copying, 0)

    session.progress(moved)

    assertEquals(moved, session.run?.several?.count)
  }

  @Test
  fun progress_withNoSeveralRun_changesNothing() {
    session.begin(Guess, Cell)

    session.progress(TapingCount(2, 3, 1, 3, 0.4f, TapingStep.Copying, 0))

    assertNull(session.run?.several)
  }

  @Test
  fun taped_afterSeveral_dropsTheCardAndCarriesOnOnceTheBeatsHavePlayed() {
    session.beginMany(Guess, Cell, severalRun)
    session.stageEnded(TapingStage.Printing)
    session.stageEnded(TapingStage.Rolling)

    session.taped(Tape)
    session.beatsPlayed()

    assertNull(session.run?.several)
    assertEquals(TapingStage.Sleeving, session.run?.stage)
    assertEquals(Tape, session.run?.tape)
  }

  @Test
  fun rewind_whileSeveralAreMadeReady_playsBackAndPutsTheTapeBack() {
    session.beginMany(Guess, Cell, severalRun)
    session.stageEnded(TapingStage.Printing)

    session.rewind()

    assertTrue(session.run?.rewinding == true)
  }

  @Test
  fun release_leavesTheWorkRunningAndTheGridClear() {
    session.beginMany(Guess, Cell, severalRun)

    session.release()

    assertNull(session.run)
    assertFalse(session.showing)
  }

  @Test
  fun skip_whileSeveralAreMadeReady_doesNothing() {
    session.beginMany(Guess, Cell, severalRun)
    session.stageEnded(TapingStage.Printing)

    session.skip()

    assertTrue(session.showing)
  }

  private fun several(videos: Int) =
    SeveralRun(
      count = tapingStart(total = videos, held = 0),
      videos = videos,
      onto = null,
      cells = emptyList(),
      actions = SeveralActions(cancel = {}, keepBrowsing = {}),
    )

  @Test
  fun beginMany_severalVideos_gathersThemAndWaitsForTheirBeats() {
    session.beginMany(Guess, Cell, several(3))

    assertTrue(session.run!!.beatsPending)
    assertEquals(3, session.run?.gather?.videos)
  }

  @Test
  fun beginMany_oneVideo_runsAsATapeOfOne() {
    session.beginMany(Guess, Cell, several(1))

    assertFalse(session.run!!.beatsPending)
    assertNull(session.run?.gather)
  }

  @Test
  fun rolling_severalVideos_holdsWhenTheTapeIsMadeUntilTheBeatsHavePlayed() {
    session.beginMany(Guess, Cell, several(3))
    session.stageEnded(TapingStage.Printing)
    session.taped(Tape)
    session.stageEnded(TapingStage.Rolling)
    assertEquals(TapingStage.Rolling, session.run?.stage)

    session.beatsPlayed()

    assertEquals(TapingStage.Sleeving, session.run?.stage)
  }

  @Test
  fun rolling_severalVideos_holdsWhenTheBeatsHavePlayedUntilTheTapeIsMade() {
    session.beginMany(Guess, Cell, several(3))
    session.stageEnded(TapingStage.Printing)
    session.beatsPlayed()
    session.stageEnded(TapingStage.Rolling)
    assertEquals(TapingStage.Rolling, session.run?.stage)

    session.taped(Tape)

    assertEquals(TapingStage.Sleeving, session.run?.stage)
  }

  @Test
  fun taped_severalVideos_keepsTheGatherAndTheVideosLeftOff() {
    session.beginMany(Guess, Cell, several(3))
    session.progress(tapingStart(total = 3, held = 0).copy(leftOff = 1))

    session.taped(Tape)

    assertNull(session.run?.several)
    assertEquals(3, session.run?.gather?.videos)
    assertEquals(1, session.run?.leftOff)
  }

  @Test
  fun release_severalVideos_dropsTheRunAndItsBeats() {
    session.beginMany(Guess, Cell, several(3))
    session.stageEnded(TapingStage.Printing)

    session.release()
    session.beatsPlayed()

    assertNull(session.run)
  }

  @Test
  fun rewind_severalVideos_playsBackwardsWhateverTheBeats() {
    session.beginMany(Guess, Cell, several(3))
    session.stageEnded(TapingStage.Printing)

    session.rewind()
    session.beatsPlayed()
    session.stageEnded(TapingStage.Rolling)

    assertTrue(session.run!!.rewinding)
    assertEquals(TapingStage.Rolling, session.run?.stage)
  }
}
