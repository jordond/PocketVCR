package com.pocketvcr.ui.components

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val FrameNanos = 16_000_000L

/** A frame every 16 ms, and what [onFrame] sees before each one. */
private class Frames(
  private val onFrame: () -> Unit = {},
) : MonotonicFrameClock {
  private var now = 0L

  override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
    yield()
    this.onFrame()
    now += FrameNanos
    return onFrame(now)
  }
}

/** The Rental's television on a phone whose density is not a whole number. */
private val television =
  TelevisionMeasure(top = 17f, frame = 16f, gap = 12f, chin = 16f, foot = 8f, shadow = 8f).rounded(Density(2.625f))

class TelevisionTipTest {
  @Test
  fun lay_wide_theTubeIsFourByThreeInsideTheFrame() {
    val lay = television.lay(Constraints(maxWidth = 971), TelevisionStance.Wide)

    assertEquals(971, lay.size.width)
    assertEquals(971 - 42 * 2, lay.tube.width)
    assertEquals((lay.tube.width * 3 / 4f).roundToInt(), lay.tube.height)
    assertEquals(42, lay.tube.left)
    assertEquals(45 + 42, lay.tube.top)
    assertEquals(lay.tube.bottom + 42 + 32 + 42 + 21 + 21, lay.size.height)
    assertEquals(lay.tube.width, lay.long)
  }

  @Test
  fun lay_tall_theTubeIsTheArtsTubeOnItsSide() {
    val lay = television.lay(Constraints(maxWidth = 971), TelevisionStance.Tall)

    // The art lies wide with a tube `long` across, whose height is rounded from it: the upright tube is that, turned.
    assertEquals(lay.long, lay.tube.height)
    assertEquals((lay.long * 3 / 4f).roundToInt(), lay.tube.width)
    assertEquals(45 + 42, lay.tube.left)
    assertEquals(42, lay.tube.top)
    assertEquals(42 * 2 + lay.long + 21, lay.size.height)
    assertTrue(
      lay.tube.right + 32 + 42 + 42 + 21 <= lay.size.width + 1,
      "the chin, the frame and the feet fit beside it",
    )
  }

  @Test
  fun lay_everyWidth_theTallTubeTurnsBackIntoTheArtsOwn() {
    (300..1200).forEach { width ->
      val lay = television.lay(Constraints(maxWidth = width), TelevisionStance.Tall)

      assertEquals((lay.tube.height / ScreenAspectRatio).roundToInt(), lay.tube.width, "at $width")
    }
  }

  @Test
  fun lay_inALimitedHeight_isNoTallerThanIt() {
    TelevisionStance.entries.forEach { stance ->
      val lay = television.lay(Constraints(maxWidth = 971, maxHeight = 700), stance)

      assertTrue(lay.size.height <= 700, "$stance is ${lay.size.height}")
      assertTrue(lay.size.width < 971)
    }
  }

  @Test
  fun turnTo_isAtRestOnlyOnceItHasTurned() =
    runTest {
      val tip = Tip(TelevisionStance.Wide)
      val rests = mutableListOf<TelevisionStance?>()

      withContext(Frames { rests += tip.rest }) { tip.turnTo(TelevisionStance.Tall, TipMotion.Topple, still = false) }

      assertTrue(rests.isNotEmpty() && rests.all { it == null })
      assertEquals(TelevisionStance.Tall, tip.rest)
      assertEquals(1f, tip.turn)
      assertEquals(-90f, tip.degrees())
    }

  @Test
  fun turnTo_aSetThatOvershoots_goesPastItsSideButItsShareDoesNot() =
    runTest {
      val tip = Tip(TelevisionStance.Wide)
      val turns = mutableListOf<Float>()
      val shares = mutableListOf<Float>()

      withContext(
        Frames {
          turns += tip.turn
          shares += tip.share
        },
      ) { tip.turnTo(TelevisionStance.Tall, TipMotion.Wobble, still = false) }

      assertTrue(turns.max() > 1f)
      assertTrue(shares.all { it in 0f..1f })
    }

  @Test
  fun turnTo_whereNothingMoves_fadesAndIsNeverPartWayRound() =
    runTest {
      val tip = Tip(TelevisionStance.Tall)
      val turns = mutableSetOf<Float>()
      val shown = mutableListOf<Float>()

      withContext(
        Frames {
          turns += tip.turn
          shown += tip.shown
        },
      ) { tip.turnTo(TelevisionStance.Wide, TipMotion.Wobble, still = true) }

      assertEquals(setOf(1f, 0f), turns)
      assertTrue(shown.min() < 0.2f)
      assertEquals(1f, tip.shown)
      assertEquals(TelevisionStance.Wide, tip.rest)
    }

  @Test
  fun turnTo_backBeforeItHasArrived_turnsFromWhereItIs() =
    runTest {
      val tip = Tip(TelevisionStance.Wide)
      var frames = 0
      val part =
        runCatching {
          withContext(Frames { if (++frames > 12) error("stopped") }) {
            tip.turnTo(TelevisionStance.Tall, TipMotion.Topple, still = false)
          }
        }
      assertTrue(part.isFailure)
      assertNull(tip.rest)
      val from = tip.turn
      assertTrue(from > 0f && from < 1f)
      val turns = mutableListOf<Float>()

      withContext(Frames { turns += tip.turn }) { tip.turnTo(TelevisionStance.Wide, TipMotion.Swivel, still = false) }

      assertEquals(from, turns.first())
      assertEquals(0f, tip.turn)
      assertEquals(TelevisionStance.Wide, tip.rest)
    }
}
