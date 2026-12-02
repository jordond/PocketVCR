package com.pocketvcr.ui.taping

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.sleeve.CassetteOnEndDegrees
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.SleeveMeasures
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import com.pocketvcr.ui.takeover.CassettePose
import com.pocketvcr.ui.takeover.DeckMetrics
import com.pocketvcr.ui.takeover.TakeoverGeometry
import com.pocketvcr.ui.takeover.shelfPose
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private const val Tolerance = 0.01f

private val Container = Size(390f, 844f)
private val Layout = SleeveLayout.of(cellWidth = 166f, measures = SleeveMeasures(shadow = 5f, cassetteInset = 8f))
private val Window = Rect(11f, 31f, 115f, 109f)
private val Cell = Rect(138f, 262f, 252f, 376f)
private val Landing =
  Layout.origin(
    position = Offset(20f, 176f),
    print = SleevePrint("Aug 14, 2024", "3:30 pm", "2 min", SleeveColor.Magenta, picture = null),
  )

private val Samples = (0..20).map { it / 20f }

private fun choreography(
  reduced: Boolean = false,
  cell: Rect? = Cell,
  landing: SleeveOrigin? = Landing,
  rootOffset: Offset = Offset.Zero,
) = TapingChoreography(TapingGeometry.of(Container, rootOffset, Layout, Window, cell, landing), reduced)

private fun at(
  stage: TapingStage,
  millis: Int,
): Float = ((millis.milliseconds - stage.start) / stage.length).toFloat()

private fun assertPoseEquals(
  expected: CassettePose,
  actual: CassettePose,
) {
  assertEquals(expected.center.x, actual.center.x, Tolerance)
  assertEquals(expected.center.y, actual.center.y, Tolerance)
  assertEquals(expected.scale, actual.scale, Tolerance)
  assertEquals(expected.rotation, actual.rotation, Tolerance)
}

private fun assertRectEquals(
  expected: Rect,
  actual: Rect,
) {
  assertEquals(expected.left, actual.left, Tolerance)
  assertEquals(expected.top, actual.top, Tolerance)
  assertEquals(expected.right, actual.right, Tolerance)
  assertEquals(expected.bottom, actual.bottom, Tolerance)
}

private fun TapingChoreography.onEndBounds(pose: CassettePose): Rect {
  val long = geometry.cassetteWidth * pose.scale
  val short = geometry.cassetteHeight * pose.scale
  return Rect(pose.center - Offset(short / 2f, long / 2f), Size(short, long))
}

class TapingChoreographyTest {
  @Test
  fun stages_lastAsLongAsTheOwnerSettled() {
    assertEquals(650.milliseconds, TapingStage.Printing.length)
    assertEquals(1150.milliseconds, TapingStage.Rolling.length)
    assertEquals(950.milliseconds, TapingStage.Sleeving.length)
    assertEquals(550.milliseconds, TapingStage.Shelving.length)
    assertEquals(500.milliseconds, TapingStage.Landed.length)
    assertEquals(1800.milliseconds, TapingStage.Sleeving.start)
    assertEquals(3800.milliseconds, TapingStage.Landed.start + TapingStage.Landed.length)
  }

  @Test
  fun stages_followInOrderAndOnlyTheMadeTapeCanBeSkipped() {
    assertEquals(TapingStage.Rolling, TapingStage.Printing.following)
    assertEquals(TapingStage.Landed, TapingStage.Shelving.following)
    assertEquals(null, TapingStage.Landed.following)
    assertEquals(
      listOf(TapingStage.Sleeving, TapingStage.Shelving, TapingStage.Landed),
      TapingStage.entries.filter { it.skippable },
    )
  }

  @Test
  fun tapingMoment_findsTheStageAndProgressOfARunWithNoHold() {
    assertEquals(TapingMoment(TapingStage.Printing, 0f), tapingMoment(0.milliseconds))
    assertEquals(TapingMoment(TapingStage.Printing, 0.5f), tapingMoment(325.milliseconds))
    assertEquals(TapingMoment(TapingStage.Rolling, 0f), tapingMoment(650.milliseconds))
    assertEquals(TapingStage.Rolling, tapingMoment(1799.milliseconds).stage)
    assertEquals(TapingMoment(TapingStage.Landed, 1f), tapingMoment(9000.milliseconds))
    assertEquals(TapingMoment(TapingStage.Printing, 0f), tapingMoment((-5).milliseconds))
  }

  @Test
  fun everyStage_endsOnWhatTheNextBeginsOn() {
    val c = choreography()
    for (stage in TapingStage.entries) {
      val next = stage.following ?: continue
      assertPoseEquals(c.cassette(stage, 1f).pose, c.cassette(next, 0f).pose)
      assertEquals(c.cassette(stage, 1f).lift, c.cassette(next, 0f).lift, Tolerance)
      assertEquals(c.sleeve(stage, 1f).topLeft, c.sleeve(next, 0f).topLeft)
      assertEquals(c.sleeve(stage, 1f).scale, c.sleeve(next, 0f).scale, Tolerance)
      assertEquals(c.yellowAlpha(stage, 1f), c.yellowAlpha(next, 0f), Tolerance)
      assertEquals(c.headlineAlpha(stage, 1f), c.headlineAlpha(next, 0f), Tolerance)
      assertEquals(c.wound(stage, 1f), c.wound(next, 0f), Tolerance)
      assertEquals(c.nameReveal(stage, 1f), c.nameReveal(next, 0f), Tolerance)
      assertEquals(c.picture(stage, 1f).alpha, c.picture(next, 0f).alpha)
      repeat(TapingStarCount) { assertEquals(c.starScale(it, stage, 1f), c.starScale(it, next, 0f), Tolerance) }
    }
  }

  @Test
  fun shelvingEnd_isWhereTheTakeoverPicksTheTapeUp() {
    val c = choreography()
    val takeover =
      TakeoverGeometry.of(
        container = Container,
        rootOffset = Offset.Zero,
        deckBounds = null,
        origin = Landing,
        metrics = DeckMetrics(fixedHeight = 110f, wellInset = 11f, defaultSideMargin = 20f),
        placeInDeck = null,
      )
    val end = c.cassette(TapingStage.Shelving, 1f)
    assertPoseEquals(takeover.shelfPose(), end.pose)
    assertEquals(0f, end.lift)
    val sleeve = c.sleeve(TapingStage.Shelving, 1f)
    assertEquals(Landing.sleeve.left, sleeve.topLeft.x, Tolerance)
    assertEquals(Landing.sleeve.top, sleeve.topLeft.y, Tolerance)
    assertEquals(1f, sleeve.scale, Tolerance)
  }

  @Test
  fun landed_theShelfDrawsTheSleeveAndTheOverlayDrawsNone() {
    val c = choreography()
    assertFalse(TapingStage.Shelving.onShelf(reducedMotion = false))
    assertTrue(TapingStage.Landed.onShelf(reducedMotion = false))
    assertEquals(1f, c.sleeve(TapingStage.Shelving, 1f).alpha)
    assertEquals(1f, c.cassette(TapingStage.Shelving, 1f).alpha)
    assertEquals(0f, c.sleeve(TapingStage.Landed, 0f).alpha)
    assertEquals(0f, c.cassette(TapingStage.Landed, 0f).alpha)
    assertEquals(0f, c.yellowAlpha(TapingStage.Landed, 0f))
  }

  @Test
  fun landedOnASpineOrACard_theSleeveFadesOutOverTheFirst200ms() {
    val fitted =
      SleeveOrigin.fitted(
        bounds = Rect(Offset(60f, 200f), Size(36f, 168f)),
        measures = SleeveMeasures(shadow = 5f, cassetteInset = 8f),
        print = Landing.print,
      )
    val c = choreography(landing = fitted)
    assertTrue(c.fadesOnShelf)
    assertEquals(1f, c.sleeve(TapingStage.Landed, 0f).alpha, Tolerance)
    assertEquals(0.5f, c.sleeve(TapingStage.Landed, at(TapingStage.Landed, 3400)).alpha, Tolerance)
    assertEquals(0f, c.cassette(TapingStage.Landed, at(TapingStage.Landed, 3500)).alpha, Tolerance)
    assertFalse(choreography().fadesOnShelf)
    assertFalse(choreography(reduced = true, landing = fitted).fadesOnShelf)
  }

  @Test
  fun fitted_isTheLargestSleeveThatFitsCentredInTheItem() {
    val bounds = Rect(Offset(60f, 200f), Size(36f, 168f))
    val fitted = SleeveOrigin.fitted(bounds, SleeveMeasures(shadow = 5f, cassetteInset = 8f), Landing.print)
    assertEquals(bounds.width, fitted.sleeve.width, Tolerance)
    assertTrue(fitted.sleeve.height <= bounds.height)
    assertEquals(bounds.center.x, fitted.sleeve.center.x, Tolerance)
    assertEquals(bounds.center.y, fitted.sleeve.center.y, Tolerance)
  }

  @Test
  fun printing_pictureLeavesItsCellAndLandsInTheSleevesWindow() {
    val c = choreography()
    val start = c.picture(TapingStage.Printing, 0f)
    assertRectEquals(Cell, start.rect)
    assertEquals(1f, start.alpha)
    assertEquals(0f, c.pictureLift(TapingStage.Printing, 0f))
    assertEquals(1f, c.pictureLift(TapingStage.Printing, at(TapingStage.Printing, 150)), Tolerance)
    for (millis in 480..640 step 40) {
      val progress = at(TapingStage.Printing, millis)
      val sleeve = c.sleeve(TapingStage.Printing, progress)
      assertRectEquals(
        c.geometry.windowAt(sleeve.topLeft, sleeve.scale),
        c.picture(TapingStage.Printing, progress).rect,
      )
    }
    assertEquals(0f, c.picture(TapingStage.Rolling, 0f).alpha)
  }

  @Test
  fun printing_sleevePopsInRoundThePictureAndSettlesCentred() {
    val c = choreography()
    assertEquals(0f, c.sleeve(TapingStage.Printing, at(TapingStage.Printing, 190)).alpha)
    assertEquals(1f, c.sleeve(TapingStage.Printing, at(TapingStage.Printing, 200)).alpha)
    val scales = Samples.map { c.sleeve(TapingStage.Printing, it).scale }
    assertTrue(scales.any { it > StageSleeveScale })
    val end = c.sleeve(TapingStage.Printing, 1f)
    assertEquals(StageSleeveScale, end.scale, Tolerance)
    assertEquals(Container.width / 2f, end.topLeft.x + Layout.sleeve.width * end.scale / 2f, Tolerance)
    assertEquals(Container.height * 0.365f, end.topLeft.y + Layout.sleeve.height * end.scale / 2f, Tolerance)
    assertEquals(1f, c.yellowAlpha(TapingStage.Printing, at(TapingStage.Printing, 300)), Tolerance)
    assertEquals(1f, c.headlineAlpha(TapingStage.Printing, at(TapingStage.Printing, 500)), Tolerance)
  }

  @Test
  fun printingWithoutACell_pictureGrowsFromTheMiddleOfTheWindow() {
    val c = choreography(cell = null)
    val start = c.picture(TapingStage.Printing, 0f)
    val window = c.geometry.windowAt(c.geometry.centred, StageSleeveScale)
    assertEquals(0f, start.alpha)
    assertEquals(window.center.x, start.rect.center.x, Tolerance)
    assertEquals(window.center.y, start.rect.center.y, Tolerance)
    assertEquals(window.width * 0.6f, start.rect.width, Tolerance)
    assertEquals(1f, c.picture(TapingStage.Printing, at(TapingStage.Printing, 150)).alpha, Tolerance)
  }

  @Test
  fun rolling_cassettePopsInFlatUnderTheSleeveAndSettlesAtRest() {
    val c = choreography()
    assertEquals(0f, c.cassette(TapingStage.Printing, 0.9f).alpha)
    assertEquals(1f, c.cassette(TapingStage.Rolling, 0f).alpha)
    val scales = Samples.map { c.cassette(TapingStage.Rolling, it).pose.scale }
    assertTrue(scales.any { it > 0.9f })
    val rest = c.cassette(TapingStage.Rolling, 1f)
    assertPoseEquals(CassettePose(Offset(Container.width / 2f, Container.height * 0.77f), 0.9f), rest.pose)
    assertEquals(1f, rest.lift)
    assertTrue(
      rest.pose.center.y - c.geometry.cassetteHeight * rest.pose.scale / 2f >
        c.geometry.centred.y + Layout.sleeve.height * StageSleeveScale,
    )
  }

  @Test
  fun rolling_reelWindsThenTheNameIsWrittenAndTheStarsPop() {
    val c = choreography()
    assertEquals(0f, c.wound(TapingStage.Rolling, at(TapingStage.Rolling, 850)))
    assertEquals(1f, c.wound(TapingStage.Rolling, at(TapingStage.Rolling, 1700)), Tolerance)
    val wound = Samples.map { c.wound(TapingStage.Rolling, it) }
    assertTrue(wound.zipWithNext().all { (before, after) -> after >= before })
    assertEquals(0f, c.nameReveal(TapingStage.Rolling, at(TapingStage.Rolling, 1150)))
    assertEquals(1f, c.nameReveal(TapingStage.Rolling, at(TapingStage.Rolling, 1650)), Tolerance)
    assertEquals(0f, c.starScale(0, TapingStage.Rolling, at(TapingStage.Rolling, 1250)))
    assertEquals(0f, c.starScale(1, TapingStage.Rolling, at(TapingStage.Rolling, 1450)))
    assertEquals(1f, c.starScale(0, TapingStage.Rolling, 1f), Tolerance)
    assertEquals(1f, c.starScale(1, TapingStage.Rolling, 1f), Tolerance)
    assertEquals(0f, c.starScale(0, TapingStage.Sleeving, at(TapingStage.Sleeving, 1950)), Tolerance)
  }

  @Test
  fun sleeving_sleeveStepsAsideSoItAndThePulledOutTapeAreCentred() {
    val c = choreography()
    val stepped = c.sleeve(TapingStage.Sleeving, at(TapingStage.Sleeving, 2300))
    val turned = c.cassette(TapingStage.Sleeving, at(TapingStage.Sleeving, 2300))
    val sleeveRight = stepped.topLeft.x + Layout.sleeve.width * stepped.scale
    val cassette = c.onEndBounds(turned.pose)
    assertEquals(CassetteOnEndDegrees, turned.pose.rotation, Tolerance)
    assertEquals(sleeveRight, cassette.left, Tolerance)
    assertEquals(stepped.topLeft.x, Container.width - cassette.right, Tolerance)
    assertEquals(1f, turned.lift)
    assertEquals(c.sleeve(TapingStage.Sleeving, 0f).topLeft.y, stepped.topLeft.y, Tolerance)
  }

  @Test
  fun sleeving_tapeSlidesIntoTheSleeveAsItsShadowCloses() {
    val c = choreography()
    val lefts =
      (2300..2650 step 50).map {
        c
          .onEndBounds(
            c.cassette(TapingStage.Sleeving, at(TapingStage.Sleeving, it)).pose,
          ).left
      }
    assertTrue(lefts.zipWithNext().all { (before, after) -> after <= before })
    val slid = c.cassette(TapingStage.Sleeving, at(TapingStage.Sleeving, 2650))
    val sleeve = c.sleeve(TapingStage.Sleeving, 1f)
    assertPoseEquals(c.geometry.sleevedPose(sleeve.topLeft, sleeve.scale, pull = 0f), slid.pose)
    assertEquals(0f, slid.lift, Tolerance)
    assertEquals(slid, c.cassette(TapingStage.Sleeving, 1f))
  }

  @Test
  fun shelving_yellowClearsWhileTheSleeveShrinksOntoItsSlot() {
    val c = choreography()
    assertEquals(1f, c.yellowAlpha(TapingStage.Sleeving, at(TapingStage.Sleeving, 2700)), Tolerance)
    assertEquals(0f, c.yellowAlpha(TapingStage.Shelving, at(TapingStage.Shelving, 3100)), Tolerance)
    assertEquals(0f, c.headlineAlpha(TapingStage.Shelving, at(TapingStage.Shelving, 2850)), Tolerance)
    val scales = Samples.map { c.sleeve(TapingStage.Shelving, it).scale }
    assertTrue(scales.zipWithNext().all { (before, after) -> after <= before })
    Samples.forEach {
      val sleeve = c.sleeve(TapingStage.Shelving, it)
      assertPoseEquals(
        c.geometry.sleevedPose(sleeve.topLeft, sleeve.scale, pull = 0f),
        c.cassette(TapingStage.Shelving, it).pose,
      )
    }
  }

  @Test
  fun shelvingWithoutASlot_sleeveStaysWhereItSteppedTo() {
    val c = choreography(landing = null)
    val stepped = c.sleeve(TapingStage.Sleeving, 1f)
    assertEquals(stepped, c.sleeve(TapingStage.Shelving, 1f))
    assertEquals(c.cassette(TapingStage.Sleeving, 1f), c.cassette(TapingStage.Shelving, 1f))
  }

  @Test
  fun reducedMotion_nothingTravelsAndTheStageCrossFadesWithTheYellow() {
    val c = choreography(reduced = true)
    for (stage in TapingStage.entries) {
      Samples.forEach {
        assertEquals(c.geometry.centred, c.sleeve(stage, it).topLeft)
        assertEquals(StageSleeveScale, c.sleeve(stage, it).scale)
        assertPoseEquals(c.geometry.restPose, c.cassette(stage, it).pose)
        assertEquals(0f, c.picture(stage, it).alpha)
        assertEquals(c.yellowAlpha(stage, it), c.sleeve(stage, it).alpha)
        assertEquals(c.yellowAlpha(stage, it), c.cassette(stage, it).alpha)
      }
    }
    assertEquals(1f, c.yellowAlpha(TapingStage.Rolling, 1f))
    assertEquals(1f, c.yellowAlpha(TapingStage.Sleeving, 1f))
    assertEquals(0f, c.yellowAlpha(TapingStage.Shelving, 1f), Tolerance)
    assertEquals(1f, c.wound(TapingStage.Rolling, 0f))
    assertTrue(TapingStage.Shelving.onShelf(reducedMotion = true))
    assertFalse(TapingStage.Sleeving.onShelf(reducedMotion = true))
  }

  @Test
  fun progressOutsideZeroToOne_isClamped() {
    val c = choreography()
    for (stage in TapingStage.entries) {
      assertEquals(c.cassette(stage, 0f), c.cassette(stage, -3f))
      assertEquals(c.cassette(stage, 1f), c.cassette(stage, 7f))
      assertEquals(c.sleeve(stage, 0f), c.sleeve(stage, -1f))
      assertEquals(c.yellowAlpha(stage, 1f), c.yellowAlpha(stage, 9f))
    }
  }

  @Test
  fun boundsInRoot_areConvertedToTheOverlaysOwnCoordinates() {
    val geometry = choreography(rootOffset = Offset(10f, 30f)).geometry
    assertEquals(Cell.left - 10f, geometry.cell?.left ?: 0f, Tolerance)
    assertEquals(Cell.top - 30f, geometry.cell?.top ?: 0f, Tolerance)
    assertEquals(Landing.sleeve.top - 30f, geometry.landing?.sleeve?.top ?: 0f, Tolerance)
    assertEquals(Landing.print, geometry.landing?.print)
  }

  @Test
  fun stageTop_belowTheSleevesShare_movesTheSleeveUnderIt() {
    val free = TapingGeometry.of(Container, Offset.Zero, Layout, Window, Cell, Landing)
    val stageTop = free.centred.y + 40f

    val pushed = TapingGeometry.of(Container, Offset.Zero, Layout, Window, Cell, Landing, stageTop = stageTop)

    assertEquals(stageTop, pushed.centred.y, Tolerance)
    assertEquals(stageTop, pushed.aside.y, Tolerance)
  }

  @Test
  fun stageTop_aboveTheSleevesShare_leavesTheSleeveWhereItWas() {
    val free = TapingGeometry.of(Container, Offset.Zero, Layout, Window, Cell, Landing)

    val held = TapingGeometry.of(Container, Offset.Zero, Layout, Window, Cell, Landing, stageTop = free.centred.y - 40f)

    assertEquals(free.centred, held.centred)
  }

  @Test
  fun missingWindow_isWorkedOutFromTheSleevesProportions() {
    val geometry = TapingGeometry.of(Container, Offset.Zero, Layout, window = null, cell = Cell, landing = Landing)
    assertEquals(Window.left, geometry.window.left, 0.5f)
    assertEquals(Window.top, geometry.window.top, 0.5f)
    assertEquals(Window.width, geometry.window.width, 0.5f)
    assertEquals(Window.height, geometry.window.height, 0.5f)
  }

  @Test
  fun flight_startsInTheCellAndLandsInTheSleevesWindowFaded() {
    val c = choreography()
    val window = c.geometry.windowAt(c.geometry.centred, StageSleeveScale)

    val start = c.flight(Cell, 0f)
    val end = c.flight(Cell, 1f)

    assertRectEquals(Cell, start.rect)
    assertEquals(1f, start.alpha, Tolerance)
    assertRectEquals(window, end.rect)
    assertEquals(0f, end.alpha, Tolerance)
  }

  @Test
  fun flight_travelsOnAnEaseOutAndFadesAsItFlies() {
    val c = choreography()
    val window = c.geometry.windowAt(c.geometry.centred, StageSleeveScale)
    val halfway = Offset((Cell.left + window.left) / 2f, (Cell.top + window.top) / 2f)

    val frame = c.flight(Cell, 0.5f)

    // Ease out has gone more than half of the way by half of the time.
    assertTrue(kotlin.math.abs(frame.rect.left - window.left) < kotlin.math.abs(halfway.x - window.left))
    assertEquals(0.5f, frame.alpha, Tolerance)
  }

  @Test
  fun flight_progressPastTheEnds_isTheStartOrTheEnd() {
    val c = choreography()

    assertEquals(c.flight(Cell, 0f), c.flight(Cell, -2f))
    assertEquals(c.flight(Cell, 1f), c.flight(Cell, 5f))
  }

  @Test
  fun flight_withReducedMotion_staysInTheWindowAndOnlyFades() {
    val c = choreography(reduced = true)
    val window = c.geometry.windowAt(c.geometry.centred, StageSleeveScale)

    for (progress in Samples) assertRectEquals(window, c.flight(Cell, progress).rect)
    assertEquals(1f, c.flight(Cell, 0f).alpha, Tolerance)
    assertEquals(0.5f, c.flight(Cell, 0.5f).alpha, Tolerance)
    assertEquals(0f, c.flight(Cell, 1f).alpha, Tolerance)
  }

  private fun gathering() =
    TapingChoreography(TapingGeometry.of(Container, Offset.Zero, Layout, Window, Cell, null), false, gathers = true)

  @Test
  fun gather_cardsLeaveTheirCellsTogetherAndLandFannedAboutTheMiddleOfTheStage() {
    val choreography = gathering()
    val start = choreography.gathered(0, 3, Cell, TapingStage.Printing, 0f)
    val landed = List(3) { choreography.gathered(it, 3, Cell, TapingStage.Printing, 1f) }

    assertEquals(Cell.center, start.center)
    assertEquals(Cell.width, start.size.width)
    assertEquals(List(3) { choreography.stacked(it, 3) }, landed)
    assertEquals(choreography.geometry.stageCenter, landed[1].center)
    assertTrue(landed[0].center.x < landed[1].center.x && landed[1].center.x < landed[2].center.x)
    assertTrue(landed[0].rotation < 0f && landed[2].rotation > 0f)
  }

  @Test
  fun gather_aVideoWithNoCell_fadesInAtItsPlaceInTheStack() {
    val choreography = gathering()
    val early = choreography.gathered(1, 3, null, TapingStage.Printing, 0.2f)

    assertEquals(choreography.stacked(1, 3).center, early.center)
    assertTrue(early.alpha > 0f && early.alpha < 1f)
  }

  @Test
  fun gather_twelveVideos_stayWithinTheStage() {
    val choreography = gathering()
    val first = choreography.stacked(0, 12)
    val last = choreography.stacked(11, 12)

    assertTrue(first.center.x - first.size.width / 2f >= 0f)
    assertTrue(last.center.x + last.size.width / 2f <= Container.width)
  }

  @Test
  fun dive_aCardLeavesTheStackForTheCassetteAndIsGoneAtTheEndOfItsBeat() {
    val choreography = gathering()
    val start = choreography.dived(1, 3, 0f)
    val end = choreography.dived(1, 3, 1f)

    assertEquals(choreography.stacked(1, 3), start)
    assertEquals(0f, end.alpha)
    assertTrue(end.size.width < start.size.width)
    assertTrue(end.center.y > start.center.y)
    assertTrue(end.center.y < choreography.geometry.restPose.center.y)
  }

  @Test
  fun gather_theSleeveWaitsForSleevingAndNoPictureFliesToItsWindow() {
    val choreography = gathering()

    assertEquals(0f, choreography.sleeve(TapingStage.Printing, 1f).alpha)
    assertEquals(0f, choreography.sleeve(TapingStage.Rolling, 1f).alpha)
    assertEquals(0f, choreography.picture(TapingStage.Printing, 0.5f).alpha)
    assertEquals(1f, choreography.sleeve(TapingStage.Sleeving, 0.5f).alpha)
    assertEquals(
      choreography(cell = Cell).sleeve(TapingStage.Sleeving, 1f),
      choreography.sleeve(TapingStage.Sleeving, 1f),
    )
  }
}
