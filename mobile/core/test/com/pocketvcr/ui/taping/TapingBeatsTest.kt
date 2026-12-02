package com.pocketvcr.ui.taping

import com.pocketvcr.designsystem.theme.SleeveColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TapingBeatsTest {
  private val actions = SeveralActions(cancel = {}, keepBrowsing = {})

  private fun gather(
    videos: Int,
    held: Int = 0,
  ) = TapingGather.of(
    SeveralRun(tapingStart(total = videos, held = held), videos, onto = null, cells = emptyList(), actions = actions),
    SleeveColor.Magenta,
  )

  private fun beats(
    gather: TapingGather,
    moment: BeatMoment,
    leftOff: Int = 0,
  ) = TapingBeats(gather, moment = { moment }, leftOff = { leftOff })

  @Test
  fun gather_aNewTape_coloursItsVideosFromTheSleeveColour() {
    val gather = gather(videos = 3)

    assertEquals(0, gather.held)
    assertEquals(listOf(SleeveColor.Magenta, SleeveColor.Teal, SleeveColor.Yellow), gather.colors)
  }

  @Test
  fun gather_ontoATape_countsTheVideosItHeldAndColoursTheNewOnesAfterThem() {
    val gather = gather(videos = 2, held = 2)

    assertEquals(2, gather.held)
    assertEquals(4, gather.colors.size)
    assertEquals(SleeveColor.Yellow, gather.colors[2])
  }

  @Test
  fun stripes_midwayThroughTheSecondBeat_fillTheFirstAndPartOfTheSecond() {
    val stripes = beats(gather(videos = 3), BeatMoment(done = 1, playing = 1, progress = 0.5f)).stripes()

    assertEquals(listOf(1f, 0.5f, 0f), stripes.map { it.filled })
    assertEquals(
      listOf(SleeveColor.Magenta.fill, SleeveColor.Teal.fill, SleeveColor.Yellow.fill),
      stripes.map { it.fill },
    )
    assertEquals(1f, stripes.map { it.share }.sum(), absoluteTolerance = 0.0001f)
  }

  @Test
  fun stripes_ontoATape_startWithItsOldStripesFilled() {
    val stripes = beats(gather(videos = 2, held = 2), BeatMoment(done = 0, playing = null, progress = 0f)).stripes()

    assertEquals(listOf(1f, 1f, 0f, 0f), stripes.map { it.filled })
  }

  @Test
  fun stripes_aVideoLeftOff_hasNoStripe() {
    val stripes = beats(gather(videos = 3), BeatMoment(done = 2, playing = null, progress = 0f), leftOff = 1).stripes()

    assertEquals(listOf(1f, 1f), stripes.map { it.filled })
  }

  @Test
  fun wound_followsTheBeatsAndIsFullWhenAllHavePlayed() {
    val gather = gather(videos = 4)

    assertEquals(0f, beats(gather, BeatMoment(0, null, 0f)).wound())
    assertEquals(0.375f, beats(gather, BeatMoment(1, 1, 0.5f)).wound())
    assertEquals(1f, beats(gather, BeatMoment(4, null, 0f)).wound())
    assertTrue(beats(gather, BeatMoment(3, null, 0f), leftOff = 1).wound() == 1f)
  }
}
