package app.bekindrewind.ui.components.takeover

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import app.bekindrewind.ui.components.DeckSlotMetrics
import app.bekindrewind.ui.theme.Motion
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val Tolerance = 0.01f

private val Metrics =
  DeckMetrics(
    slot = DeckSlotMetrics(inset = 11f, gap = 8f, displayWidth = 70f, slotHeight = 38f),
    defaultHeight = 60f,
    defaultSideMargin = 20f,
  )
private val Container = Size(400f, 800f)
private val DeckBounds = Rect(20f, 600f, 380f, 660f)
private val Origin = Rect(40f, 100f, 140f, 220f)

private fun choreography(
  reduced: Boolean = false,
  afterConversion: Boolean = true,
  origin: Rect? = null,
  deckBounds: Rect? = DeckBounds,
) = TakeoverChoreography(
  TakeoverGeometry.of(Container, Offset.Zero, deckBounds, origin, afterConversion, Metrics),
  reduced,
)

private val Samples = (0..20).map { it / 20f }

private fun assertPoseEquals(
  expected: CassettePose,
  actual: CassettePose,
) {
  assertEquals(expected.center.x, actual.center.x, Tolerance)
  assertEquals(expected.center.y, actual.center.y, Tolerance)
  assertEquals(expected.scale, actual.scale, Tolerance)
  assertEquals(expected.tiltDegrees, actual.tiltDegrees, Tolerance)
}

class TakeoverChoreographyTest {
  @Test
  fun seatingEnd_cassetteIsInsideTheSlot_andClipHidesIt() {
    val c = choreography()
    val end = c.cassette(TakeoverStage.Seating, 1f)
    val apparentHalf =
      c.geometry.cassetteHeight * end.pose.scale * cos(degreesToRadians(end.pose.tiltDegrees)) / 2f
    assertTrue(end.pose.center.y - apparentHalf >= c.geometry.slot.top)
    assertEquals(c.geometry.slot.center.x, end.pose.center.x, Tolerance)
    assertEquals(c.geometry.slot.top, end.clipBottom)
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
    assertEquals(0f, c.curtainOffset(TakeoverStage.Threading, 0f))
    assertEquals(1f, c.magentaAlpha(TakeoverStage.Seating, 1f), Tolerance)
  }

  @Test
  fun convertingEnd_matchesSeatingStart() {
    val c = choreography()
    assertPoseEquals(c.cassette(TakeoverStage.Converting, 1f).pose, c.cassette(TakeoverStage.Seating, 0f).pose)
    assertEquals(c.starScale(0, TakeoverStage.Converting, 1f), c.starScale(0, TakeoverStage.Seating, 0f))
    assertEquals(c.yellowAlpha(TakeoverStage.Converting), c.yellowAlpha(TakeoverStage.Seating))
  }

  @Test
  fun seatingFromTheShelf_startsAtTheOrigin() {
    val c = choreography(afterConversion = false, origin = Origin)
    val start = c.cassette(TakeoverStage.Seating, 0f).pose
    assertEquals(Origin.center.x, start.center.x, Tolerance)
    assertEquals(Origin.center.y, start.center.y, Tolerance)
    assertEquals(0f, c.yellowAlpha(TakeoverStage.Seating))
  }

  @Test
  fun seatingWithoutAnOrigin_startsBelowTheBottomCentre() {
    val c = choreography(afterConversion = false)
    val start = c.cassette(TakeoverStage.Seating, 0f).pose
    assertEquals(Container.width / 2f, start.center.x, Tolerance)
    assertTrue(start.center.y - c.geometry.cassetteHeight / 2f >= Container.height)
  }

  @Test
  fun threadingCurtain_dropsMonotonicallyFromCoveringToOffScreen() {
    val c = choreography()
    val offsets = Samples.map { c.curtainOffset(TakeoverStage.Threading, it) }
    assertEquals(0f, offsets.first())
    assertEquals(Container.height, offsets.last(), Tolerance)
    assertTrue(offsets.zipWithNext().all { (a, b) -> b >= a })
  }

  @Test
  fun threadingCurtain_afterAThirdOfTheStep_hasDroppedVisibly() {
    val c = choreography()
    val dropped = c.curtainOffset(TakeoverStage.Threading, 1f / 3f)
    assertTrue(dropped >= Container.height * 0.1f)
  }

  @Test
  fun unthreadingCurtain_risesMonotonicallyAndMirrorsThreading() {
    val c = choreography()
    val offsets = Samples.map { c.curtainOffset(TakeoverStage.Unthreading, it) }
    assertEquals(Container.height, offsets.first(), Tolerance)
    assertEquals(0f, offsets.last(), Tolerance)
    assertTrue(offsets.zipWithNext().all { (a, b) -> b <= a })
  }

  @Test
  fun reducedMotion_cassetteNeverTravelsOrTilts() {
    val c = choreography(reduced = true)
    val rest = c.geometry.restPose()
    for (stage in listOf(TakeoverStage.Seating, TakeoverStage.Unseating)) {
      Samples.forEach { assertPoseEquals(rest, c.cassette(stage, it).pose) }
    }
    Samples.forEach { assertPoseEquals(rest, c.cassette(TakeoverStage.Converting, it).pose) }
  }

  @Test
  fun reducedMotion_curtainAndDeckStayPutWhileGroundsCrossFade() {
    val c = choreography(reduced = true)
    Samples.forEach {
      assertEquals(0f, c.curtainOffset(TakeoverStage.Threading, it))
      assertEquals(0f, c.curtainOffset(TakeoverStage.Unthreading, it))
      assertEquals(0f, c.deck(TakeoverStage.Seating, it).offsetY)
    }
    assertEquals(1f, c.magentaAlpha(TakeoverStage.Threading, 0f), Tolerance)
    assertEquals(0f, c.magentaAlpha(TakeoverStage.Threading, 1f), Tolerance)
    assertEquals(0f, c.magentaAlpha(TakeoverStage.Unthreading, 0f), Tolerance)
    assertEquals(1f, c.magentaAlpha(TakeoverStage.Unthreading, 1f), Tolerance)
  }

  @Test
  fun progressOutsideZeroToOne_isClamped() {
    val c = choreography()
    for (stage in TakeoverStage.entries) {
      assertEquals(c.cassette(stage, 0f), c.cassette(stage, -3f))
      assertEquals(c.cassette(stage, 1f), c.cassette(stage, 7f))
      assertEquals(c.curtainOffset(stage, 1f), c.curtainOffset(stage, 2f))
      assertEquals(c.deck(stage, 0f), c.deck(stage, -1f))
      assertEquals(c.magentaAlpha(stage, 1f), c.magentaAlpha(stage, 9f))
    }
  }

  @Test
  fun converting_picturePopsOntoTheLabelThenFadesWhileTheNameIsWritten() {
    val c = choreography()
    val start = c.picture(TakeoverStage.Converting, 0f)
    val end = c.picture(TakeoverStage.Converting, 1f)
    assertTrue(start.rect.width > end.rect.width)
    assertEquals(0f, end.alpha)
    assertEquals(0f, c.nameReveal(TakeoverStage.Converting, 0f))
    assertEquals(1f, c.nameReveal(TakeoverStage.Converting, 1f))
    assertEquals(1f, c.nameReveal(TakeoverStage.Seating, 0f))
  }

  @Test
  fun converting_shellOvershootsWithPopAndSettlesAtRest() {
    val c = choreography()
    val scales = Samples.map { c.cassette(TakeoverStage.Converting, it).pose.scale }
    assertTrue(scales.any { it > 1f })
    assertEquals(1f, scales.last(), Tolerance)
  }

  @Test
  fun converting_starsPopAndThenShrinkAwayInSeating() {
    val c = choreography()
    assertEquals(0f, c.starScale(0, TakeoverStage.Converting, 0f))
    assertEquals(1f, c.starScale(1, TakeoverStage.Converting, 1f))
    assertEquals(0f, c.starScale(0, TakeoverStage.Seating, 1f), Tolerance)
    assertEquals(0f, c.starScale(0, TakeoverStage.Threading, 0.5f))
  }

  @Test
  fun seating_flapShutsOnlyAtTheEnd() {
    val c = choreography()
    assertEquals(0f, c.deck(TakeoverStage.Seating, 0.5f).flap)
    assertEquals(1f, c.deck(TakeoverStage.Seating, 1f).flap)
    assertTrue(Samples.all { c.deck(TakeoverStage.Seating, it).flap in 0f..1f })
    assertEquals(0f, c.deck(TakeoverStage.Unseating, 1f).flap)
  }

  @Test
  fun seating_cassetteTipsAndTravelsToTheSlot() {
    val c = choreography()
    val mid = c.cassette(TakeoverStage.Seating, 0.5f).pose
    assertNotEquals(0f, mid.tiltDegrees)
    assertTrue(mid.scale < 1f)
    assertTrue(mid.center.y < c.geometry.slot.top)
  }

  @Test
  fun missingDeckBounds_centresADefaultDeckNearTheBottom() {
    val c = choreography(deckBounds = null)
    assertEquals(Container.width / 2f, c.geometry.deck.center.x, Tolerance)
    assertEquals(Metrics.defaultHeight, c.geometry.deck.height, Tolerance)
    assertTrue(c.geometry.deck.center.y > Container.height / 2f)
  }

  @Test
  fun boundsInRoot_areConvertedToTheOverlaysOwnCoordinates() {
    val geometry = TakeoverGeometry.of(Container, Offset(10f, 30f), DeckBounds, Origin, true, Metrics)
    assertEquals(DeckBounds.left - 10f, geometry.deck.left, Tolerance)
    assertEquals(DeckBounds.top - 30f, geometry.deck.top, Tolerance)
    assertEquals(Origin.top - 30f, geometry.origin?.top ?: 0f, Tolerance)
  }

  @Test
  fun stages_followInOrderAndEndTheRun() {
    assertEquals(TakeoverStage.Seating, TakeoverStage.Converting.following)
    assertEquals(TakeoverStage.Threading, TakeoverStage.Seating.following)
    assertEquals(null, TakeoverStage.Threading.following)
    assertEquals(TakeoverStage.Unseating, TakeoverStage.Unthreading.following)
    assertEquals(null, TakeoverStage.Unseating.following)
  }

  @Test
  fun springCurve_overshootsAndSettlesExactly() {
    val curve = SpringCurve(Motion.Pop, 750f)
    assertEquals(0f, curve.at(0f))
    assertEquals(1f, curve.at(1f))
    assertTrue((1..99).map { curve.at(it / 100f) }.any { it > 1f })
  }
}
