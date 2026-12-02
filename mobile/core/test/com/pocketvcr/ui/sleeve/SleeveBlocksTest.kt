package com.pocketvcr.ui.sleeve

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.ui.sleeve.SleeveBlock.State
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private fun part(
  id: String,
  ready: Boolean = true,
  length: Duration = 1.minutes,
  to: Duration? = null,
) = TapePart(PartId(id), VideoRef.File(id), length, from = null, to = to, recordedAt = null, ready = ready)

class SleeveBlocksTest {
  private fun blocks(
    vararg parts: TapePart,
    gone: Set<PartId> = emptySet(),
    unmade: Set<PartId> = emptySet(),
    sleeve: Sleeve = Sleeve.Magenta,
  ) = sleeveBlocks(sleeve, parts.toList(), gone, unmade)

  @Test
  fun sleeveBlocks_tapeOfOne_isNullSoItIsDrawnWhole() {
    assertNull(blocks(part("a")))
    assertNull(blocks(part("a", ready = false), gone = setOf(PartId("a"))))
  }

  @Test
  fun sleeveBlocks_allReady_areAllReady() {
    assertEquals(List(3) { State.Ready }, blocks(part("a"), part("b"), part("c"))?.map { it.state })
  }

  @Test
  fun sleeveBlocks_aVideoNotReady_isNotReady() {
    assertEquals(listOf(State.Ready, State.NotReady), blocks(part("a"), part("b", ready = false))?.map { it.state })
  }

  @Test
  fun sleeveBlocks_aGoneVideo_isMissingAndKeepsItsPlace() {
    assertEquals(
      listOf(State.Ready, State.NotReady, State.Missing),
      blocks(part("a"), part("b", ready = false), part("c"), gone = setOf(PartId("c")))?.map { it.state },
    )
  }

  @Test
  fun sleeveBlocks_aGoneVideoThatIsNotReady_isMissing() {
    assertEquals(
      listOf(State.Missing, State.Missing, State.Ready),
      blocks(part("a"), part("b", ready = false), part("c"), gone = setOf(PartId("a"), PartId("b")))?.map { it.state },
    )
  }

  @Test
  fun sleeveBlocks_aVideoWhoseCopyIsNotMade_isNotReadyThoughMarkedReady() {
    assertEquals(
      listOf(State.Ready, State.NotReady),
      blocks(part("a"), part("b"), unmade = setOf(PartId("b")))?.map { it.state },
    )
  }

  @Test
  fun sleeveBlocks_videosThatPlay_takeTheSleeveColourThenTheOthersInOrder() {
    assertEquals(
      listOf(SleeveColor.Teal, SleeveColor.Yellow, SleeveColor.InkSoft),
      blocks(part("a"), part("b"), part("c"), sleeve = Sleeve.Teal)?.map { it.color },
    )
  }

  @Test
  fun sleeveBlocks_aVideoThatDoesNotPlay_hasNoColourAndTheNextTakesItsColour() {
    assertEquals(
      listOf(SleeveColor.Magenta, null, null, SleeveColor.Teal),
      blocks(part("a"), part("b", ready = false), part("c"), part("d"), gone = setOf(PartId("c")))?.map { it.color },
    )
  }

  @Test
  fun sleeveBlocks_shares_followTheTrimmedLengths() {
    val shares = blocks(part("a", length = 30.seconds), part("b", to = 30.seconds), part("c"))!!.map { it.share }

    assertEquals(listOf(0.25f, 0.25f, 0.5f), shares)
  }

  @Test
  fun stripeShares_aVeryShortVideo_stillTakesTheLeastShareAndAllAddUpToOne() {
    val shares = stripeShares(listOf(1_000L, 600_000L, 600_000L))

    assertTrue(shares[0] > 0.05f)
    assertEquals(1f, shares.sum(), absoluteTolerance = 0.0001f)
  }

  @Test
  fun stripeShares_noLengthKnown_areEven() {
    assertEquals(listOf(0.5f, 0.5f), stripeShares(listOf(0L, 0L)))
  }

  @Test
  fun stripeShares_moreVideosThanTheLeastShareAllows_stillAddUpToOne() {
    val shares = stripeShares(List(20) { 1_000L })

    assertEquals(1f, shares.sum(), absoluteTolerance = 0.0001f)
  }

  @Test
  fun labelStripes_blocks_giveThePlayingVideosTheirColourAndLeaveTheUnmadeBare() {
    val stripes =
      blocks(part("a"), part("b", ready = false), part("c"), gone = setOf(PartId("c")))!!
        .labelStripes(missing = SleeveColor.Lime.fill)

    assertEquals(listOf(SleeveColor.Magenta.fill, null, SleeveColor.Lime.fill), stripes.map { it.fill })
    assertEquals(1f, stripes.map { it.share }.sum(), absoluteTolerance = 0.0001f)
  }
}
