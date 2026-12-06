package com.pocketvcr.ui.taping

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.sleeve.CassetteOnEndDegrees
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.SleeveMeasures
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import com.pocketvcr.ui.takeover.CaseLidOpen
import com.pocketvcr.ui.takeover.CassettePose
import com.pocketvcr.ui.takeover.DeckMetrics
import com.pocketvcr.ui.takeover.TakeoverGeometry
import com.pocketvcr.ui.takeover.shelfPose
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private const val Tolerance = 0.01f

private val Container = Size(390f, 844f)
private val Layout = SleeveLayout.of(cellWidth = 166f, measures = SleeveMeasures(shadow = 5f, cassetteInset = 8f))
private val Window = Rect(11f, 31f, 115f, 109f)
private val Cell = Rect(138f, 262f, 252f, 376f)
private val Print = SleevePrint("Aug 14, 2024", "3:30 pm", "2 min", SleeveColor.Magenta, picture = null)
private val SleevedLanding = Layout.origin(Offset(20f, 176f), Print)
private val CasedLanding = Layout.origin(Offset(20f, 176f), Print.copy(case = TapeCase.Clamshell))

private fun TapingStage.startMillis(): Int = start.inWholeMilliseconds.toInt()

private val SleevingStart = TapingStage.Sleeving.startMillis()
private val ShelvingStart = TapingStage.Shelving.startMillis()
private val LandedStart = TapingStage.Landed.startMillis()

private fun choreography(
  cased: Boolean,
  landing: SleeveOrigin? = if (cased) CasedLanding else SleevedLanding,
  reduced: Boolean = false,
  gathers: Boolean = false,
) = TapingChoreography(
  TapingGeometry.of(Container, Offset.Zero, Layout, Window, Cell, landing, cased = cased),
  reduced,
  gathers,
)

// Gives the stage and its progress at [millis] into the run.
private fun moment(millis: Int): TapingMoment = tapingMoment(millis.milliseconds)

private fun TapingChoreography.lidAt(millis: Int): TapingLidFrame =
  moment(millis).let { assertNotNull(lid(it.stage, it.progress)) }

private fun TapingChoreography.cassetteAt(millis: Int) = moment(millis).let { cassette(it.stage, it.progress) }

private fun TapingChoreography.caseAt(millis: Int) = moment(millis).let { sleeve(it.stage, it.progress) }

private fun assertPoseEquals(
  expected: CassettePose,
  actual: CassettePose,
) {
  assertEquals(expected.center.x, actual.center.x, Tolerance)
  assertEquals(expected.center.y, actual.center.y, Tolerance)
  assertEquals(expected.scale, actual.scale, Tolerance)
  assertEquals(expected.rotation, actual.rotation, Tolerance)
}

class TapingCaseTest {
  @Test
  fun beats_fillTheSleevingStepExactly() {
    assertEquals(
      TapingStage.Sleeving.length.inWholeMilliseconds
        .toFloat(),
      CaseSwingLength + CaseDropLength + CaseShutLength,
    )
    assertEquals(500f, CaseSwingLength)
    assertEquals(150f, CaseDropLength)
    assertEquals(300f, CaseShutLength)
  }

  @Test
  fun lid_isShutUntilSleeving_opensWhileTheTapeSwingsIn_andShutsAsTheStepEnds() {
    val c = choreography(cased = true)
    val swingEnd = SleevingStart + CaseSwingLength.toInt()
    val dropEnd = swingEnd + CaseDropLength.toInt()

    for (millis in 0 until SleevingStart step 25) assertEquals(0f, c.lidAt(millis).angle)
    assertEquals(CaseLidOpen, c.lidAt(swingEnd).angle, Tolerance)
    assertEquals(CaseLidOpen, c.lidAt(dropEnd).angle, Tolerance)
    assertTrue(c.lidAt(ShelvingStart - 10).angle > 0f)
    assertEquals(0f, c.lid(TapingStage.Sleeving, 1f)?.angle)
    for (millis in ShelvingStart..LandedStart step 25) {
      assertEquals(0f, c.lidAt(millis).angle)
    }
  }

  @Test
  fun tape_swingsInOnEndOverTheTray_thenDropsOntoThePostsBeforeTheLidShuts() {
    val c = choreography(cased = true)
    val swingEnd = SleevingStart + CaseSwingLength.toInt()
    val dropEnd = swingEnd + CaseDropLength.toInt()
    val geometry = c.geometry

    assertPoseEquals(geometry.restPose, c.cassetteAt(SleevingStart).pose)
    val held = c.cassetteAt(swingEnd)
    assertPoseEquals(geometry.casedPose(geometry.aside, geometry.stageScale, raised = 1f), held.pose)
    assertEquals(CassetteOnEndDegrees, held.pose.rotation)
    assertEquals(1f, held.lift)
    for (millis in dropEnd until ShelvingStart step 10) {
      val seated = c.cassetteAt(millis)
      assertPoseEquals(geometry.casedPose(geometry.aside, geometry.stageScale), seated.pose)
      assertEquals(0f, seated.lift, Tolerance)
    }
  }

  @Test
  fun tape_neverDrawsOverALidThatIsNotOpen() {
    val c = choreography(cased = true)
    for (millis in 0..LandedStart) {
      val lid = c.lidAt(millis)
      if (lid.angle <= 90f) assertTrue(lid.covers, "At $millis ms the tape is drawn over a lid open ${lid.angle}")
    }
    // The lid is over the seated tape from a quarter turn until it is shut.
    val swingEnd = SleevingStart + CaseSwingLength.toInt()
    val dropEnd = swingEnd + CaseDropLength.toInt()
    assertTrue(c.lidAt(dropEnd + 250).covers)
  }

  @Test
  fun case_opensAsideWithItsHingeInTheMiddle() {
    val c = choreography(cased = true)
    val case = c.caseAt(SleevingStart + CaseSwingLength.toInt())

    assertEquals(Container.width / 2f, case.topLeft.x, Tolerance)
    assertEquals(c.geometry.stageScale, case.scale)
    assertEquals(Layout.case.size, c.geometry.box.size)
  }

  @Test
  fun openCase_standsAt1point4WhereItFits_andSmallerToFitANarrowWindow() {
    val wide = TapingGeometry.of(Size(900f, 844f), Offset.Zero, Layout, Window, Cell, CasedLanding, cased = true)
    val narrow = choreography(cased = true).geometry

    assertEquals(StageSleeveScale, wide.stageScale)
    assertEquals(StageSleeveScale, choreography(cased = false).geometry.stageScale)
    assertTrue(narrow.stageScale < StageSleeveScale)
    assertTrue(narrow.aside.x - narrow.box.width * narrow.stageScale >= 0f)
    assertTrue(narrow.aside.x + narrow.box.width * narrow.stageScale <= Container.width)
  }

  @Test
  fun shrinkOntoTheShelf_startsAndEndsAsTheSleevesDoes() {
    val cased = choreography(cased = true)
    val sleeved = choreography(cased = false)
    val steps = (0..20).map { it / 20f }
    for (q in steps) {
      val case = cased.sleeve(TapingStage.Shelving, q)
      val sleeve = sleeved.sleeve(TapingStage.Shelving, q)
      val caseShare =
        (case.scale - cased.geometry.stageScale) / (cased.geometry.landingScale - cased.geometry.stageScale)
      val sleeveShare = (sleeve.scale - StageSleeveScale) / (sleeved.geometry.landingScale - StageSleeveScale)
      assertEquals(sleeveShare, caseShare, Tolerance)
      assertEquals(sleeve.alpha, case.alpha)
    }
    assertEquals(cased.geometry.stageScale, cased.sleeve(TapingStage.Sleeving, 1f).scale)
    val landed = cased.sleeve(TapingStage.Shelving, 1f)
    assertEquals(CasedLanding.sleeve.left, landed.topLeft.x, Tolerance)
    assertEquals(CasedLanding.sleeve.top, landed.topLeft.y, Tolerance)
    assertEquals(1f, landed.scale, Tolerance)
  }

  @Test
  fun shelvingEnd_isWhereTheTakeoverPicksTheTapeUpFromTheCase() {
    val c = choreography(cased = true)
    val takeover =
      TakeoverGeometry.of(
        container = Container,
        rootOffset = Offset.Zero,
        deckBounds = null,
        origin = CasedLanding,
        metrics = DeckMetrics(fixedHeight = 110f, wellInset = 11f, defaultSideMargin = 20f),
        placeInDeck = null,
      )

    assertPoseEquals(takeover.shelfPose(), c.cassette(TapingStage.Shelving, 1f).pose)
  }

  @Test
  fun landed_theShelfDrawsTheCaseAndItsStickerAsItDoesTheSleeve() {
    val c = choreography(cased = true)

    assertTrue(TapingStage.Landed.onShelf(reducedMotion = false))
    assertEquals(0f, c.sleeve(TapingStage.Landed, 0f).alpha)
    assertEquals(0f, c.cassette(TapingStage.Landed, 0f).alpha)
    assertEquals(1f, c.sleeve(TapingStage.Shelving, 1f).alpha)
  }

  @Test
  fun everyStage_endsOnWhatTheNextBeginsOn() {
    for (c in listOf(choreography(cased = true), choreography(cased = true, gathers = true))) {
      for (stage in TapingStage.entries) {
        val next = stage.following ?: continue
        assertPoseEquals(c.cassette(stage, 1f).pose, c.cassette(next, 0f).pose)
        assertEquals(c.cassette(stage, 1f).lift, c.cassette(next, 0f).lift, Tolerance)
        assertEquals(c.sleeve(stage, 1f).topLeft, c.sleeve(next, 0f).topLeft)
        assertEquals(c.lid(stage, 1f), c.lid(next, 0f))
      }
    }
  }

  @Test
  fun sleevedTape_hasNoLid_andMovesAsBefore() {
    val c = choreography(cased = false)

    assertNull(c.lid(TapingStage.Sleeving, 0.5f))
    assertEquals(Layout.sleeve, c.geometry.box)
  }

  @Test
  fun reducedMotion_keepsTheLidShutAndTheTapeAtRest() {
    val c = choreography(cased = true, reduced = true)
    for (millis in 0..LandedStart step 25) {
      assertEquals(0f, c.lidAt(millis).angle)
      assertPoseEquals(c.geometry.restPose, c.cassetteAt(millis).pose)
    }
  }
}
