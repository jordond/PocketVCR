package com.pocketvcr.ui.takeover

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.drawing.centeredRect
import com.pocketvcr.ui.hardware.WellCover
import com.pocketvcr.ui.hardware.deck.deckHeightFor
import com.pocketvcr.ui.sequence.SpringCurve
import com.pocketvcr.ui.sleeve.CassetteOnEndDegrees
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.SleeveMeasures
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private const val Tolerance = 0.01f

private val Metrics = DeckMetrics(fixedHeight = 110f, wellInset = 11f, defaultSideMargin = 20f)
private val PlaceInDeck = Rect(24f, 19f, 324f, 184f)
private val Container = Size(400f, 800f)
private val DeckBounds = Rect(20f, 480f, 380f, 770f)
private val Origin =
  SleeveLayout
    .of(cellWidth = 166f, measures = SleeveMeasures(shadow = 5f, cassetteInset = 8f))
    .origin(
      position = Offset(40f, 100f),
      print = SleevePrint("Aug 14, 2024", "Wednesday evening", "2 min", SleeveColor.Teal, picture = null),
    )

// 240 of Seating's 2400 ms.
private const val PullEnd = 0.1f
private const val GlideEnd = 0.6f
private const val DropEnd = 0.78f
private const val SettleEnd = 0.9f
private const val CarriageRise = 16f

private fun choreography(
  reduced: Boolean = false,
  origin: SleeveOrigin? = null,
  deckBounds: Rect? = DeckBounds,
  placeInDeck: Rect? = PlaceInDeck,
  cover: WellCover = WellCover.Lid,
) = TakeoverChoreography(
  TakeoverGeometry.of(Container, Offset.Zero, deckBounds, origin, Metrics, placeInDeck),
  reduced,
  cover,
  CarriageRise,
)

private val Samples = (0..20).map { it / 20f }

// The first 45 percent of Threading's motion takes 1350 of its 2175 ms.
private fun threading(motion: Float): Float =
  if (motion <= 0.45f) {
    motion / 0.45f * 1350f / 2175f
  } else {
    (1350f + (motion - 0.45f) / 0.55f * 825f) / 2175f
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

private fun TakeoverChoreography.bounds(pose: CassettePose): Rect {
  val long = geometry.cassetteWidth * pose.scale
  val short = geometry.cassetteHeight * pose.scale
  return if (pose.rotation == 0f) {
    centeredRect(pose.center, long, short)
  } else {
    centeredRect(pose.center, short, long)
  }
}

class TakeoverChoreographyTest {
  @Test
  fun seatingEnd_cassetteLiesInItsPlaceInTheWell_withNoShadow() {
    val c = choreography()
    val end = c.cassette(TakeoverStage.Seating, 1f)
    val place = PlaceInDeck.translate(DeckBounds.topLeft)
    assertEquals(place.center.x, end.pose.center.x, Tolerance)
    assertEquals(place.center.y, end.pose.center.y, Tolerance)
    assertEquals(place.width, c.geometry.cassetteWidth * end.pose.scale, Tolerance)
    assertEquals(0f, end.lift, Tolerance)
    assertTrue(end.seated)
  }

  @Test
  fun unseatingStart_equalsSeatingEnd() {
    val c = choreography()
    assertPoseEquals(c.cassette(TakeoverStage.Seating, 1f).pose, c.cassette(TakeoverStage.Unseating, 0f).pose)
    assertEquals(c.deck(TakeoverStage.Seating, 1f), c.deck(TakeoverStage.Unseating, 0f))
  }

  @Test
  fun seatingEnd_matchesThreadingStart() {
    val c = choreography()
    assertPoseEquals(c.cassette(TakeoverStage.Seating, 1f).pose, c.cassette(TakeoverStage.Threading, 0f).pose)
    assertEquals(c.deck(TakeoverStage.Seating, 1f), c.deck(TakeoverStage.Threading, 0f))
    assertEquals(1f, c.washAlpha(TakeoverStage.Seating, 1f), Tolerance)
    assertEquals(1f, c.washAlpha(TakeoverStage.Threading, 0f), Tolerance)
  }

  @Test
  fun seatingFromTheShelf_startsOnEndWhereTheCassetteIsInItsSleeve() {
    val c = choreography(origin = Origin)
    val start = c.cassette(TakeoverStage.Seating, 0f)
    assertEquals(CassetteOnEndDegrees, start.pose.rotation)
    assertEquals(Origin.cassette.center.x, start.pose.center.x, Tolerance)
    assertEquals(Origin.cassette.center.y, start.pose.center.y, Tolerance)
    assertEquals(Origin.cassette.height, c.geometry.cassetteWidth * start.pose.scale, Tolerance)
    assertEquals(Origin.cassette.width, c.geometry.cassetteHeight * start.pose.scale, Tolerance)
    assertEquals(0f, start.lift, Tolerance)
  }

  @Test
  fun seatingFromTheShelf_pullsTheCassetteClearOfItsSleeveBeforeItGlides() {
    val c = choreography(origin = Origin)
    val halfway = c.cassette(TakeoverStage.Seating, PullEnd / 2f).pose
    assertTrue(c.bounds(halfway).left < Origin.sleeve.right)
    assertEquals(Origin.cassette.center.y, halfway.center.y, Tolerance)
    assertEquals(CassetteOnEndDegrees, halfway.rotation)

    val pulled = c.cassette(TakeoverStage.Seating, PullEnd)
    assertEquals(Origin.sleeve.right, c.bounds(pulled.pose).left, Tolerance)
    assertEquals(Origin.cassette.center.y, pulled.pose.center.y, Tolerance)
    assertEquals(CassetteOnEndDegrees, pulled.pose.rotation)
    assertEquals(1f, pulled.lift, Tolerance)

    val lefts = (0..10).map { c.bounds(c.cassette(TakeoverStage.Seating, PullEnd * it / 10f).pose).left }
    assertTrue(lefts.zipWithNext().all { (before, after) -> after >= before })
  }

  @Test
  fun seatingFromTheShelf_turnsTheCassetteFlatByTheTimeItHoversOverTheWell() {
    val c = choreography(origin = Origin)
    val rotations = Samples.map { c.cassette(TakeoverStage.Seating, it).pose.rotation }
    assertTrue(rotations.zipWithNext().all { (before, after) -> after >= before })
    val hovering = c.cassette(TakeoverStage.Seating, GlideEnd).pose
    val seated = c.geometry.seatedPose()
    assertEquals(0f, hovering.rotation, Tolerance)
    assertEquals(seated.center.x, hovering.center.x, Tolerance)
    assertEquals(0f, c.cassette(TakeoverStage.Seating, 1f).pose.rotation)
    assertEquals(0f, c.cassette(TakeoverStage.Threading, 0.5f).pose.rotation)
  }

  @Test
  fun sleeve_staysPutWhileTheTapeIsPulled_thenDropsOffTheScreen() {
    val c = choreography(origin = Origin)
    assertEquals(SleeveFrame(offsetY = 0f, covers = true), c.sleeve(TakeoverStage.Seating, 0f))
    assertEquals(SleeveFrame(offsetY = 0f, covers = true), c.sleeve(TakeoverStage.Seating, PullEnd * 0.9f))
    assertEquals(false, c.sleeve(TakeoverStage.Seating, PullEnd)?.covers)

    val drops = (2..5).map { c.sleeve(TakeoverStage.Seating, it / 20f)?.offsetY ?: Float.MAX_VALUE }
    assertTrue(drops.zipWithNext().all { (before, after) -> after >= before })
    // The leave curve is slow to start, so most of the fall is in the last of it.
    val late = c.sleeve(TakeoverStage.Seating, 0.29f)?.offsetY ?: 0f
    val fall = Container.height - Origin.sleeve.top
    assertTrue(late > fall / 2f && late < fall)
    assertNull(c.sleeve(TakeoverStage.Seating, 0.3f))
    assertNull(c.sleeve(TakeoverStage.Seating, GlideEnd))
    assertNull(c.sleeve(TakeoverStage.Threading, 0f))
    assertNull(c.sleeve(TakeoverStage.Unthreading, 1f))
  }

  @Test
  fun sleeve_isDrawnOnlyForATapeFromTheShelfThatMoves() {
    assertNull(choreography().sleeve(TakeoverStage.Seating, 0f))
    assertNull(choreography(reduced = true, origin = Origin).sleeve(TakeoverStage.Seating, 0f))
  }

  @Test
  fun ejectToTheShelf_endsWhereTheInsertBegan() {
    val c = choreography(origin = Origin)
    assertEquals(c.cassette(TakeoverStage.Seating, 0f), c.cassette(TakeoverStage.Unseating, 1f))
    assertEquals(c.sleeve(TakeoverStage.Seating, 0f), c.sleeve(TakeoverStage.Unseating, 1f))
    assertEquals(c.deck(TakeoverStage.Seating, 0f), c.deck(TakeoverStage.Unseating, 1f))
  }

  @Test
  fun reducedMotionFromTheShelf_hasNoPullAndNoTurn() {
    val c = choreography(reduced = true, origin = Origin)
    Samples.forEach { assertPoseEquals(c.geometry.restPose(), c.cassette(TakeoverStage.Seating, it).pose) }
  }

  @Test
  fun seatingWithoutAnOrigin_startsBelowTheBottomCentre() {
    val c = choreography()
    val start = c.cassette(TakeoverStage.Seating, 0f).pose
    assertEquals(Container.width / 2f, start.center.x, Tolerance)
    assertTrue(start.center.y - c.geometry.cassetteHeight / 2f >= Container.height)
    assertEquals(0f, start.rotation)
    assertEquals(start, c.cassette(TakeoverStage.Seating, PullEnd).pose)
    assertEquals(1f, c.cassette(TakeoverStage.Seating, 0f).lift, Tolerance)
  }

  @Test
  fun seating_cassetteStaysFlatHoversLargerThenDropsAsItsShadowCloses() {
    val c = choreography()
    val seated = c.geometry.seatedPose()
    val hovering = c.cassette(TakeoverStage.Seating, 0.6f)
    assertPoseEquals(CassettePose(seated.center, hovering.pose.scale), hovering.pose)
    assertTrue(hovering.pose.scale > seated.scale)
    assertEquals(1f, hovering.lift, Tolerance)
    assertFalse(hovering.seated)

    val lifts = Samples.map { c.cassette(TakeoverStage.Seating, it).lift }
    assertTrue(lifts.zipWithNext().all { (before, after) -> after <= before })
    assertEquals(0f, c.cassette(TakeoverStage.Seating, 0.78f).lift, Tolerance)
  }

  @Test
  fun seating_everyCover_endsWithTheCassetteInItsPlaceAndThreadsFromThere() {
    WellCover.entries.forEach { cover ->
      val c = choreography(cover = cover)
      val end = c.cassette(TakeoverStage.Seating, 1f)
      val seated = c.geometry.seatedPose()
      val lifted = if (cover == WellCover.Carriage) Offset(0f, CarriageRise) else Offset.Zero

      assertPoseEquals(seated.copy(center = seated.center - lifted), end.pose)
      assertTrue(end.seated, "$cover")
      assertEquals(0f, end.lift, Tolerance, "$cover")
      assertPoseEquals(seated, c.cassette(TakeoverStage.Threading, 0f).pose)
    }
  }

  @Test
  fun seating_everyCover_hasLandedBeforeTheDeckTakesTheCassette() {
    WellCover.entries.forEach { cover ->
      val c = choreography(cover = cover)
      val landed = c.cassette(TakeoverStage.Seating, 1f).pose

      assertPoseEquals(landed, c.cassette(TakeoverStage.Seating, SettleEnd).pose)
      assertEquals(0f, c.cassette(TakeoverStage.Seating, DropEnd).lift, Tolerance, "$cover")
    }
  }

  @Test
  fun seating_ontoACarriage_landsWhereItRestsPoppedUp() {
    val c = choreography(cover = WellCover.Carriage)
    val seated = c.geometry.seatedPose()

    val hovering = c.cassette(TakeoverStage.Seating, GlideEnd).pose
    assertEquals(seated.center.y - CarriageRise, hovering.center.y, Tolerance)
    assertEquals(seated.center.x, hovering.center.x, Tolerance)
    assertTrue(hovering.scale > seated.scale)
  }

  @Test
  fun seating_underAFlap_comesUpFromBelowItsPlace() {
    val c = choreography(cover = WellCover.Flap)
    val seated = c.geometry.seatedPose()

    val waiting = c.cassette(TakeoverStage.Seating, GlideEnd).pose
    assertEquals(seated.center.x, waiting.center.x, Tolerance)
    assertTrue(waiting.center.y > seated.center.y + c.geometry.place.height / 2)

    val heights =
      Samples.filter { it >= GlideEnd }.map {
        c
          .cassette(TakeoverStage.Seating, it)
          .pose.center.y
      }
    assertTrue(heights.zipWithNext().all { (before, after) -> after <= before + Tolerance })
  }

  @Test
  fun seating_throughADoor_popsUpFromSmallWhereItLies() {
    val c = choreography(cover = WellCover.Door)
    val seated = c.geometry.seatedPose()

    val waiting = c.cassette(TakeoverStage.Seating, GlideEnd).pose
    assertPoseEquals(CassettePose(seated.center, waiting.scale), waiting)
    assertTrue(waiting.scale < seated.scale)

    val largest =
      (0..100).maxOf {
        c.cassette(TakeoverStage.Seating, GlideEnd + (DropEnd - GlideEnd) * it / 100f).pose.scale
      }
    assertTrue(largest > seated.scale, "the pop passes its size and comes back")
  }

  @Test
  fun seating_underAShutter_slidesInFromTheLeft() {
    val c = choreography(cover = WellCover.Shutter)
    val seated = c.geometry.seatedPose()

    val waiting = c.cassette(TakeoverStage.Seating, GlideEnd).pose
    assertEquals(seated.center.y, waiting.center.y, Tolerance)
    assertTrue(waiting.center.x < seated.center.x - c.geometry.place.width / 4)
    assertTrue(
      c
        .cassette(TakeoverStage.Seating, 0.66f)
        .pose.center.x > waiting.center.x,
    )
  }

  @Test
  fun seating_fromTheSide_waitsFlatPastTheDecksLeftEdgeAndSlidesInAtItsSeatedSize() {
    val c = choreography(origin = Origin, cover = WellCover.Side)
    val seated = c.geometry.seatedPose()

    val waiting = c.cassette(TakeoverStage.Seating, GlideEnd).pose
    assertEquals(0f, waiting.rotation)
    assertEquals(seated.center.y, waiting.center.y, Tolerance)
    assertEquals(seated.scale, waiting.scale, Tolerance)
    assertEquals(c.geometry.deck.left, c.bounds(waiting).right, Tolerance)

    val slide = (0..100).map { GlideEnd + (DropEnd - GlideEnd) * it / 100f }
    slide.forEach { at ->
      val pose = c.cassette(TakeoverStage.Seating, at).pose
      assertEquals(seated.center.y, pose.center.y, Tolerance, "$at")
      assertEquals(seated.scale, pose.scale, Tolerance, "$at")
    }
    assertTrue(
      c
        .cassette(TakeoverStage.Seating, 0.66f)
        .pose.center.x > waiting.center.x,
    )
    assertPoseEquals(seated, c.cassette(TakeoverStage.Seating, SettleEnd).pose)
  }

  @Test
  fun seating_fromTheSide_holdsTheGateOpenFromTheSlidesStartToTheSeat() {
    val c = choreography(origin = Origin, cover = WellCover.Side)

    Samples.filter { it < SettleEnd }.forEach { at ->
      assertEquals(0f, c.deck(TakeoverStage.Seating, at).lid, "$at")
      assertEquals(0f, c.deck(TakeoverStage.Unseating, 1f - at).lid, "$at")
    }
    assertFalse(c.cassette(TakeoverStage.Seating, SettleEnd - 0.01f).seated)
    assertTrue(c.cassette(TakeoverStage.Seating, SettleEnd).seated)
    assertEquals(1f, c.deck(TakeoverStage.Seating, 1f).lid, Tolerance)
  }

  @Test
  fun seating_fromTheSide_matchesTheOtherCoversDeckFromTheSeatOn() {
    val side = choreography(origin = Origin, cover = WellCover.Side)
    WellCover.entries.filter { it != WellCover.Carriage }.forEach { cover ->
      val other = choreography(origin = Origin, cover = cover)
      TakeoverStage.entries.forEach { stage ->
        Samples.forEach { at ->
          assertEquals(other.deck(stage, at), side.deck(stage, at), "$cover $stage $at")
          assertEquals(other.washAlpha(stage, at), side.washAlpha(stage, at), "$cover $stage $at")
          val forward = if (stage.reversed) 1f - at else at
          if (stage.forward == TakeoverStage.Threading || forward >= SettleEnd) {
            assertEquals(other.cassette(stage, at), side.cassette(stage, at), "$cover $stage $at")
          }
        }
      }
    }
  }

  @Test
  fun seating_fromTheSide_withReducedMotion_crossFadesAsTheOthers() {
    val side = choreography(reduced = true, origin = Origin, cover = WellCover.Side)
    val lid = choreography(reduced = true, origin = Origin)
    TakeoverStage.entries.forEach { stage ->
      Samples.forEach { at ->
        assertEquals(lid.cassette(stage, at), side.cassette(stage, at), "$stage $at")
        assertEquals(lid.deck(stage, at), side.deck(stage, at), "$stage $at")
      }
    }
  }

  @Test
  fun unseating_everyCover_isSeatingBackwards() {
    WellCover.entries.forEach { cover ->
      val c = choreography(cover = cover)
      Samples.forEach { at ->
        assertPoseEquals(c.cassette(TakeoverStage.Seating, at).pose, c.cassette(TakeoverStage.Unseating, 1f - at).pose)
      }
    }
  }

  @Test
  fun seating_deckHasTheCassetteOnceItHasSettled() {
    val c = choreography()
    assertFalse(c.cassette(TakeoverStage.Seating, 0.85f).seated)
    assertTrue(c.cassette(TakeoverStage.Seating, 0.9f).seated)
    assertPoseEquals(c.geometry.seatedPose(), c.cassette(TakeoverStage.Seating, 0.9f).pose)
    assertTrue(c.cassette(TakeoverStage.Threading, 0.5f).seated)
    assertTrue(c.cassette(TakeoverStage.Unthreading, 0.5f).seated)
  }

  @Test
  fun seating_lidShutsOnlyAtTheEnd() {
    val c = choreography()
    assertEquals(0f, c.deck(TakeoverStage.Seating, 0.8f).lid)
    assertEquals(1f, c.deck(TakeoverStage.Seating, 1f).lid, Tolerance)
    assertTrue(Samples.all { c.deck(TakeoverStage.Seating, it).lid in 0f..1f })
    assertEquals(0f, c.deck(TakeoverStage.Unseating, 1f).lid)
  }

  @Test
  fun seating_deckRisesFromBelowTheScreen() {
    val c = choreography()
    assertEquals(Container.height - DeckBounds.top, c.deck(TakeoverStage.Seating, 0f).offsetY, Tolerance)
    assertEquals(0f, c.deck(TakeoverStage.Seating, 0.3f).offsetY, Tolerance)
  }

  @Test
  fun threading_magentaClearsToThePlayerEarlyInTheStep() {
    val c = choreography()
    val alphas = Samples.map { c.washAlpha(TakeoverStage.Threading, it) }
    assertTrue(alphas.zipWithNext().all { (before, after) -> after <= before })
    assertEquals(0f, c.washAlpha(TakeoverStage.Threading, threading(0.15f)), Tolerance)
    assertEquals(0f, c.washAlpha(TakeoverStage.Unthreading, 0f), Tolerance)
    assertEquals(1f, c.washAlpha(TakeoverStage.Unthreading, 1f), Tolerance)
  }

  @Test
  fun reducedMotion_cassetteNeverTravels() {
    val c = choreography(reduced = true)
    val rest = c.geometry.restPose()
    for (stage in listOf(TakeoverStage.Seating, TakeoverStage.Unseating)) {
      Samples.forEach {
        assertPoseEquals(rest, c.cassette(stage, it).pose)
        assertFalse(c.cassette(stage, it).seated)
      }
    }
  }

  @Test
  fun reducedMotion_deckAndTelevisionStayPutWhileGroundsCrossFade() {
    val c = choreography(reduced = true)
    Samples.forEach {
      assertEquals(0f, c.deck(TakeoverStage.Seating, it).offsetY)
      assertEquals(0f, TakeoverMechanism.televisionRaise(TakeoverStage.Threading, it, reducedMotion = true))
      assertEquals(1f, TakeoverMechanism.chromeAlpha(TakeoverStage.Threading, it, reducedMotion = true))
    }
    assertEquals(1f, c.washAlpha(TakeoverStage.Threading, 0f), Tolerance)
    assertEquals(0f, c.washAlpha(TakeoverStage.Threading, 1f), Tolerance)
    assertEquals(0f, c.washAlpha(TakeoverStage.Unthreading, 0f), Tolerance)
    assertEquals(1f, c.washAlpha(TakeoverStage.Unthreading, 1f), Tolerance)
  }

  @Test
  fun progressOutsideZeroToOne_isClamped() {
    val c = choreography()
    for (stage in TakeoverStage.entries) {
      assertEquals(c.cassette(stage, 0f), c.cassette(stage, -3f))
      assertEquals(c.cassette(stage, 1f), c.cassette(stage, 7f))
      assertEquals(c.deck(stage, 0f), c.deck(stage, -1f))
      assertEquals(c.washAlpha(stage, 1f), c.washAlpha(stage, 9f))
      assertEquals(TakeoverMechanism.takeUpTurns(stage, 1f), TakeoverMechanism.takeUpTurns(stage, 4f))
    }
  }

  @Test
  fun mechanism_supplyHubTurnsOneAndAHalfTimesAsATapeIsWoundOn() {
    assertEquals(0f, TakeoverMechanism.windingTurns(0f), Tolerance)
    assertEquals(-1.5f, TakeoverMechanism.windingTurns(1f), Tolerance)
    assertEquals(-1.5f, TakeoverMechanism.windingTurns(4f), Tolerance)
  }

  @Test
  fun mechanism_spindlesEngageBothHubsTheSameWayAsTheCassetteLands() {
    assertEquals(0f, TakeoverMechanism.supplyTurns(TakeoverStage.Seating, 0.78f))
    assertEquals(0f, TakeoverMechanism.takeUpTurns(TakeoverStage.Seating, 0.78f))
    val engaged = 18f / 360f
    assertEquals(engaged, TakeoverMechanism.supplyTurns(TakeoverStage.Seating, 0.95f), Tolerance)
    assertEquals(engaged, TakeoverMechanism.takeUpTurns(TakeoverStage.Seating, 0.95f), Tolerance)
    assertEquals(
      TakeoverMechanism.supplyTurns(TakeoverStage.Seating, 1f),
      TakeoverMechanism.supplyTurns(TakeoverStage.Threading, 0f),
    )
  }

  @Test
  fun mechanism_threadingTurnsTheHubsAQuarterTurnApart() {
    val supply =
      TakeoverMechanism.supplyTurns(TakeoverStage.Threading, 1f) -
        TakeoverMechanism.supplyTurns(TakeoverStage.Threading, 0f)
    val takeUp =
      TakeoverMechanism.takeUpTurns(TakeoverStage.Threading, 1f) -
        TakeoverMechanism.takeUpTurns(TakeoverStage.Threading, 0f)
    assertEquals(-0.25f, supply, Tolerance)
    assertEquals(0.25f, takeUp, Tolerance)
    assertEquals(
      TakeoverMechanism.SupplyTurnsLoaded,
      TakeoverMechanism.supplyTurns(TakeoverStage.Threading, 1f),
      Tolerance,
    )
    assertEquals(
      TakeoverMechanism.TakeUpTurnsLoaded,
      TakeoverMechanism.takeUpTurns(TakeoverStage.Threading, 1f),
      Tolerance,
    )
    assertEquals(
      TakeoverMechanism.TakeUpTurnsLoaded,
      TakeoverMechanism.takeUpTurns(TakeoverStage.Unthreading, 0f),
      Tolerance,
    )
  }

  @Test
  fun mechanism_lidFollowsSeatingAndStaysShutWhileThreaded() {
    assertEquals(0f, TakeoverMechanism.lid(TakeoverStage.Seating, 0.85f))
    assertEquals(1f, TakeoverMechanism.lid(TakeoverStage.Seating, 1f), Tolerance)
    assertEquals(1f, TakeoverMechanism.lid(TakeoverStage.Threading, 0.3f))
    assertEquals(1f, TakeoverMechanism.lid(TakeoverStage.Unthreading, 0.3f))
    assertEquals(1f, TakeoverMechanism.lid(TakeoverStage.Unseating, 0f), Tolerance)
    assertEquals(0f, TakeoverMechanism.lid(TakeoverStage.Unseating, 1f))
  }

  @Test
  fun mechanism_televisionDropsInFromTheTopWithOvershootAndLeavesTheSameWay() {
    assertEquals(1f, TakeoverMechanism.televisionRaise(TakeoverStage.Seating, 1f, reducedMotion = false))
    assertEquals(1f, TakeoverMechanism.televisionRaise(TakeoverStage.Threading, 0f, reducedMotion = false))
    assertEquals(
      0f,
      TakeoverMechanism.televisionRaise(TakeoverStage.Threading, threading(0.4f), reducedMotion = false),
      Tolerance,
    )
    assertEquals(0f, TakeoverMechanism.televisionRaise(TakeoverStage.Threading, 1f, reducedMotion = false))
    val raises =
      (0..40).map {
        TakeoverMechanism.televisionRaise(
          TakeoverStage.Threading,
          threading(it / 100f),
          reducedMotion = false,
        )
      }
    assertTrue(raises.any { it < 0f })
    assertEquals(0f, TakeoverMechanism.televisionRaise(TakeoverStage.Unthreading, 0f, reducedMotion = false))
    assertEquals(1f, TakeoverMechanism.televisionRaise(TakeoverStage.Unthreading, 1f, reducedMotion = false))
  }

  @Test
  fun mechanism_screenComesOnAsTheTelevisionLandsThenTheBarFills() {
    assertFalse(TakeoverMechanism.televisionOn(TakeoverStage.Seating, 1f))
    assertFalse(TakeoverMechanism.televisionOn(TakeoverStage.Threading, threading(0.39f)))
    assertTrue(TakeoverMechanism.televisionOn(TakeoverStage.Threading, threading(0.41f)))
    assertNull(TakeoverMechanism.loadingBar(TakeoverStage.Threading, threading(0.44f)))
    assertEquals(0f, TakeoverMechanism.loadingBar(TakeoverStage.Threading, threading(0.46f)) ?: 1f, 0.05f)
    assertEquals(1f, TakeoverMechanism.loadingBar(TakeoverStage.Threading, threading(0.95f)) ?: 0f, Tolerance)
    assertNull(TakeoverMechanism.loadingBar(TakeoverStage.Unthreading, 0.5f))
  }

  @Test
  fun mechanism_loadingBarStarts1350MillisecondsIntoThreading() {
    val length = TakeoverStage.Threading.length
    val justBefore = ((1350.milliseconds - 20.milliseconds) / length).toFloat()
    val justAfter = ((1350.milliseconds + 20.milliseconds) / length).toFloat()
    assertNull(TakeoverMechanism.loadingBar(TakeoverStage.Threading, justBefore))
    assertEquals(0f, TakeoverMechanism.loadingBar(TakeoverStage.Threading, justAfter) ?: 1f, 0.05f)
  }

  @Test
  fun mechanism_titleAndButtonsFadeInOverTheLastThirdOfThreading() {
    assertEquals(0f, TakeoverMechanism.chromeAlpha(TakeoverStage.Seating, 1f, reducedMotion = false))
    assertEquals(
      0f,
      TakeoverMechanism.chromeAlpha(TakeoverStage.Threading, threading(0.7f), reducedMotion = false),
      Tolerance,
    )
    assertEquals(1f, TakeoverMechanism.chromeAlpha(TakeoverStage.Threading, 1f, reducedMotion = false))
  }

  @Test
  fun mechanism_displayFindsTheTapeLateInSeating() {
    assertFalse(TakeoverMechanism.tapeIn(TakeoverStage.Seating, 0.79f))
    assertTrue(TakeoverMechanism.tapeIn(TakeoverStage.Seating, 0.8f))
    assertTrue(TakeoverMechanism.tapeIn(TakeoverStage.Threading, 0f))
    assertTrue(TakeoverMechanism.tapeIn(TakeoverStage.Unthreading, 0f))
  }

  @Test
  fun missingDeckBounds_centresADefaultDeckNearTheBottom() {
    val c = choreography(deckBounds = null)
    val width = Container.width - 2f * Metrics.defaultSideMargin
    assertEquals(Container.width / 2f, c.geometry.deck.center.x, Tolerance)
    assertEquals(deckHeightFor(width, Metrics.fixedHeight, Metrics.wellInset), c.geometry.deck.height, Tolerance)
    assertTrue(c.geometry.deck.center.y > Container.height / 2f)
  }

  @Test
  fun missingPlace_isWorkedOutFromTheDecksProportions() {
    val c = choreography(placeInDeck = null)
    val well = DeckBounds.width - 2f * Metrics.wellInset
    assertEquals(well * 300f / 326f, c.geometry.place.width, Tolerance)
    assertTrue(c.geometry.place.left > DeckBounds.left + Metrics.wellInset)
    assertTrue(c.geometry.place.top > DeckBounds.top + Metrics.wellInset)
    assertTrue(c.geometry.place.bottom < DeckBounds.bottom)
  }

  @Test
  fun boundsInRoot_areConvertedToTheOverlaysOwnCoordinates() {
    val geometry = TakeoverGeometry.of(Container, Offset(10f, 30f), DeckBounds, Origin, Metrics, PlaceInDeck)
    assertEquals(DeckBounds.left - 10f, geometry.deck.left, Tolerance)
    assertEquals(DeckBounds.top - 30f, geometry.deck.top, Tolerance)
    assertEquals(DeckBounds.top - 30f + PlaceInDeck.top, geometry.place.top, Tolerance)
    assertEquals(Origin.sleeve.top - 30f, geometry.origin?.sleeve?.top ?: 0f, Tolerance)
    assertEquals(Origin.cassette.left - 10f, geometry.origin?.cassette?.left ?: 0f, Tolerance)
    assertEquals(Origin.print, geometry.origin?.print)
  }

  @Test
  fun stages_followInOrderAndEndTheRun() {
    assertEquals(TakeoverStage.Threading, TakeoverStage.Seating.following)
    assertEquals(null, TakeoverStage.Threading.following)
    assertEquals(TakeoverStage.Unseating, TakeoverStage.Unthreading.following)
    assertEquals(null, TakeoverStage.Unseating.following)
  }

  @Test
  fun stages_lastAsLongAsTheOwnerSettled() {
    assertEquals(2400.milliseconds, TakeoverStage.Seating.length)
    assertEquals(2175.milliseconds, TakeoverStage.Threading.length)
    assertEquals(900.milliseconds, TakeoverStage.Unthreading.length)
    assertEquals(1300.milliseconds, TakeoverStage.Unseating.length)
  }

  @Test
  fun springCurve_overshootsAndSettlesExactly() {
    val curve = SpringCurve(Motion.Pop, 750f)
    assertEquals(0f, curve.at(0f))
    assertEquals(1f, curve.at(1f))
    assertTrue((1..99).map { curve.at(it / 100f) }.any { it > 1f })
  }
}
