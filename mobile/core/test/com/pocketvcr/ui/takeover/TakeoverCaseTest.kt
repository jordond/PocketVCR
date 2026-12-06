package com.pocketvcr.ui.takeover

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.hardware.WellCover
import com.pocketvcr.ui.sleeve.CassetteOnEndDegrees
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.SleeveMeasures
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val Tolerance = 0.01f
private const val GlideEnd = 0.6f

private val Metrics = DeckMetrics(fixedHeight = 110f, wellInset = 11f, defaultSideMargin = 20f)
private val PlaceInDeck = Rect(24f, 19f, 324f, 184f)
private val Container = Size(400f, 800f)
private val DeckBounds = Rect(20f, 480f, 380f, 770f)
private val Layout = SleeveLayout.of(cellWidth = 166f, measures = SleeveMeasures(shadow = 5f, cassetteInset = 8f))
private val Print = SleevePrint("Aug 14, 2024", "Wednesday evening", "2 min", SleeveColor.Teal, picture = null)
private val Sleeved = Layout.origin(Offset(40f, 100f), Print)
private val Cased = Layout.origin(Offset(40f, 100f), Print.copy(case = TapeCase.Clamshell))

// Fine enough to catch a frame where the lid and the tape disagree.
private val Fine = (0..400).map { it / 400f }

private fun choreography(
  origin: SleeveOrigin?,
  reduced: Boolean = false,
  cover: WellCover = WellCover.Lid,
) = TakeoverChoreography(
  TakeoverGeometry.of(Container, Offset.Zero, DeckBounds, origin, Metrics, PlaceInDeck),
  reduced,
  cover,
  carriageRise = 16f,
)

class TakeoverCaseTest {
  @Test
  fun origin_ofACasedTape_isTheShutCaseCentredInTheCellWithTheTapeOnEndInItsTray() {
    val case = Layout.case.translate(Offset(40f, 100f))

    assertEquals(case, Cased.sleeve)
    assertEquals(Layout.sleeve.height, case.height, Tolerance)
    assertEquals(Layout.cell.width / 2f + 40f, case.center.x, Tolerance)
    assertEquals(case.center.x, Cased.cassette.center.x, Tolerance)
    assertEquals(case.center.y, Cased.cassette.center.y, Tolerance)
    assertTrue(Cased.cassette.left >= case.left && Cased.cassette.right <= case.right)
    assertTrue(Cased.cassette.top >= case.top && Cased.cassette.bottom <= case.bottom)
    assertEquals(TapeCase.Clamshell, Cased.case)
  }

  @Test
  fun aCasedTape_drawsTheCaseAndNoSleeve_andASleevedTapeNoCase() {
    assertNull(choreography(Cased).sleeve(TakeoverStage.Seating, 0f))
    assertNotNull(choreography(Cased).case(TakeoverStage.Seating, 0f))
    assertNull(choreography(Sleeved).case(TakeoverStage.Seating, 0f))
    assertNull(choreography(null).case(TakeoverStage.Seating, 0f))
  }

  @Test
  fun lid_swingsOpenToNearlyFlatOverTheFirstPartOfTheMove() {
    val c = choreography(Cased)

    assertEquals(0f, c.case(TakeoverStage.Seating, 0f)?.lidAngle)
    assertEquals(CaseLidOpen, c.case(TakeoverStage.Seating, 0.3f * GlideEnd)?.lidAngle ?: 0f, Tolerance)
    assertEquals(170f, CaseLidOpen)
    val angles = Fine.mapNotNull { c.case(TakeoverStage.Seating, it)?.lidAngle }
    assertTrue(angles.zipWithNext().all { (a, b) -> b >= a })
  }

  @Test
  fun lid_coversTheTapeUntilItIsOpen_andTheTapeStaysInTheTrayUnderIt() {
    val c = choreography(Cased)
    val start = c.cassette(TakeoverStage.Seating, 0f).pose
    var uncovered = false
    for (q in Fine) {
      val case = c.case(TakeoverStage.Seating, q) ?: break
      if (case.covers) {
        assertFalse(uncovered, "The lid covered the tape again at $q")
        assertPoseEquals(start, c.cassette(TakeoverStage.Seating, q).pose)
        assertEquals(0f, c.cassette(TakeoverStage.Seating, q).lift, Tolerance)
      } else {
        uncovered = true
        assertTrue(case.lidAngle > 160f, "The tape came out from under a lid open only ${case.lidAngle} at $q")
      }
    }
    assertTrue(uncovered)
  }

  @Test
  fun tape_neverDrawsOverALidThatIsNotOpen() {
    val c = choreography(Cased)
    for (stage in listOf(TakeoverStage.Seating, TakeoverStage.Unseating)) {
      for (q in Fine) {
        val case = c.case(stage, q) ?: continue
        if (case.lidAngle < 90f) assertTrue(case.covers, "$stage at $q draws the tape over a shut lid")
      }
    }
  }

  @Test
  fun tape_liftsOffThePostsLargerBeforeTheGlide_thenTurnsFlatOnTheWay() {
    val c = choreography(Cased)
    val start = c.cassette(TakeoverStage.Seating, 0f).pose
    val lifted = c.cassette(TakeoverStage.Seating, 0.55f * GlideEnd).pose

    assertPoseEquals(choreography(Cased).geometry.shelfPose(), start)
    assertEquals(start.center.x, lifted.center.x, Tolerance)
    assertTrue(lifted.center.y < start.center.y)
    assertEquals(start.scale * 1.08f, lifted.scale, Tolerance)
    assertEquals(CassetteOnEndDegrees, lifted.rotation, Tolerance)
    assertEquals(1f, c.cassette(TakeoverStage.Seating, 0.55f * GlideEnd).lift, Tolerance)
    val flat = c.cassette(TakeoverStage.Seating, GlideEnd).pose
    assertEquals(0f, flat.rotation, Tolerance)
    val halfway = c.cassette(TakeoverStage.Seating, (0.55f * GlideEnd + GlideEnd) / 2f).pose
    assertTrue(halfway.rotation > CassetteOnEndDegrees && halfway.rotation < 0f)
  }

  @Test
  fun case_dropsOffTheScreenAfterTheTapeLeavesIt_beforeTheGlideEnds() {
    val c = choreography(Cased)

    assertEquals(0f, c.case(TakeoverStage.Seating, 0.55f * GlideEnd)?.offsetY)
    val falling = assertNotNull(c.case(TakeoverStage.Seating, 0.8f * GlideEnd))
    assertTrue(falling.offsetY > 0f)
    assertNull(c.case(TakeoverStage.Seating, 0.9f * GlideEnd))
    assertNull(c.case(TakeoverStage.Seating, GlideEnd))
    assertNull(c.case(TakeoverStage.Threading, 0f))
  }

  @Test
  fun unseating_isSeatingBackwards_endingWithTheLidShutOverTheTape() {
    val c = choreography(Cased)
    for (q in Fine) {
      val seating = c.case(TakeoverStage.Seating, q)
      val unseating = c.case(TakeoverStage.Unseating, 1f - q)
      assertEquals(seating?.covers, unseating?.covers)
      assertEquals(seating?.lidAngle ?: 0f, unseating?.lidAngle ?: 0f, Tolerance)
      assertEquals(seating?.offsetY ?: 0f, unseating?.offsetY ?: 0f, Tolerance)
      assertPoseEquals(c.cassette(TakeoverStage.Seating, q).pose, c.cassette(TakeoverStage.Unseating, 1f - q).pose)
    }
    val end = assertNotNull(c.case(TakeoverStage.Unseating, 1f))
    assertEquals(0f, end.lidAngle)
    assertTrue(end.covers)
  }

  @Test
  fun reducedMotion_crossFadesAsForASleeve() {
    val cased = choreography(Cased, reduced = true)
    val sleeved = choreography(Sleeved, reduced = true)
    for (q in Fine) {
      assertNull(cased.case(TakeoverStage.Seating, q))
      assertEquals(sleeved.cassette(TakeoverStage.Seating, q), cased.cassette(TakeoverStage.Seating, q))
      assertEquals(sleeved.washAlpha(TakeoverStage.Seating, q), cased.washAlpha(TakeoverStage.Seating, q))
    }
  }

  @Test
  fun aCasedTape_handsOffAtGlideEndFlatAndJoinsTheSideLoad() {
    val c = choreography(Cased, cover = WellCover.Side)
    val handOff = c.cassette(TakeoverStage.Seating, GlideEnd).pose
    val seated = c.geometry.seatedPose()

    assertEquals(0f, handOff.rotation, Tolerance)
    assertEquals(seated.scale, handOff.scale, Tolerance)
    assertEquals(seated.center.y, handOff.center.y, Tolerance)
    assertTrue(handOff.center.x < DeckBounds.left)
    assertNull(c.case(TakeoverStage.Seating, GlideEnd))
    // The glide eases to a stop at the join, and the slide picks up from rest.
    val glide = Fine.filter { it in 0.59f..GlideEnd }.map { c.cassette(TakeoverStage.Seating, it).pose.center }
    glide.zipWithNext().forEach { (a, b) -> assertTrue((b - a).getDistance() < 2f, "$a to $b") }
    val slide =
      (0..2).map {
        c
          .cassette(TakeoverStage.Seating, GlideEnd + it / 400f)
          .pose.center.x
      }
    assertTrue(slide[1] - slide[0] <= slide[2] - slide[1], "$slide")
  }

  @Test
  fun deckHalf_isUnchangedFrameForFrame() {
    for (cover in WellCover.entries) {
      val cased = choreography(Cased, cover = cover)
      for (sleeved in listOf(choreography(Sleeved, cover = cover), choreography(null, cover = cover))) {
        for (stage in TakeoverStage.entries) {
          for (q in Fine) {
            assertEquals(sleeved.deck(stage, q), cased.deck(stage, q), "$cover $stage $q")
            assertEquals(sleeved.washAlpha(stage, q), cased.washAlpha(stage, q))
            val forward = if (stage.reversed) 1f - q else q
            if (stage.forward == TakeoverStage.Threading || forward >= GlideEnd) {
              assertEquals(sleeved.cassette(stage, q), cased.cassette(stage, q), "$cover $stage $q")
            }
          }
        }
      }
    }
  }

  @Test
  fun sleevedTape_movesAsItDidBeforeTheCase() {
    val c = choreography(Sleeved)
    val start = c.cassette(TakeoverStage.Seating, 0f)

    assertPoseEquals(c.geometry.shelfPose(), start.pose)
    assertEquals(0f, start.lift)
    val pulled = c.cassette(TakeoverStage.Seating, 0.1f)
    assertPoseEquals(
      c.geometry.shelfPose().copy(center = c.geometry.shelfPose().center + c.geometry.pullOut),
      pulled.pose,
    )
    assertEquals(1f, pulled.lift, Tolerance)
  }
}

private fun assertPoseEquals(
  expected: CassettePose,
  actual: CassettePose,
) {
  assertEquals(expected.center.x, actual.center.x, Tolerance)
  assertEquals(expected.center.y, actual.center.y, Tolerance)
  assertEquals(expected.scale, actual.scale, Tolerance)
  assertEquals(expected.rotation, actual.rotation, Tolerance)
}
