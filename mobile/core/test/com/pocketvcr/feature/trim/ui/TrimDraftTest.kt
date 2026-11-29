package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.model.tape.FrameGrid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class TrimDraftTest {
  private val whole = TrimDraft.whole(4.minutes)

  @Test
  fun whole_aVideo_startsAtZeroAndEndsAtItsLength() {
    assertTrue(whole.whole)
    assertEquals(4.minutes, whole.part)
  }

  @Test
  fun of_missingEnds_areTheVideosOwn() {
    assertEquals(whole, TrimDraft.of(null, null, 4.minutes))
  }

  @Test
  fun of_anEndPastTheVideo_isHeldToTheVideo() {
    assertEquals(TrimDraft(10.seconds, 4.minutes, 4.minutes), TrimDraft.of(10.seconds, 9.minutes, 4.minutes))
  }

  @Test
  fun of_aStartTooCloseToTheEnd_leavesTheMinimum() {
    val draft = TrimDraft.of(59.seconds, 60.seconds, 4.minutes)

    assertEquals(2.seconds, draft.part)
  }

  @Test
  fun withStart_anywhereInside_isThatFrame() {
    val moved = whole.withStart(114.seconds)

    assertEquals(114.seconds, moved.draft.from)
    assertNull(moved.stop)
  }

  @Test
  fun withStart_pastTheLatest_stopsATwoSecondsFromTheEnd() {
    val moved = whole.withEnd(100.seconds).draft.withStart(100.seconds)

    assertEquals(98.seconds, moved.draft.from)
    assertEquals(TabLimit.Minimum, moved.stop)
  }

  @Test
  fun withStart_beforeTheVideo_isTheStart() {
    assertEquals(0.seconds, whole.withStart((-5).seconds).draft.from)
  }

  @Test
  fun withEnd_pastTheVideo_isTheEndAndSaysSo() {
    val moved = whole.withEnd(9.minutes)

    assertEquals(4.minutes, moved.draft.to)
    assertEquals(TabLimit.VideoEnd, moved.stop)
  }

  @Test
  fun withEnd_beforeTheMinimum_stopsAtTheMinimum() {
    val moved = whole.withStart(100.seconds).draft.withEnd(101.seconds)

    assertEquals(102.seconds, moved.draft.to)
    assertEquals(TabLimit.Minimum, moved.stop)
  }

  @Test
  fun withEnd_exactlyTheMinimum_isNotAStop() {
    val moved = whole.withStart(100.seconds).draft.withEnd(102.seconds)

    assertEquals(102.seconds, moved.draft.to)
    assertNull(moved.stop)
  }

  @Test
  fun moved_eachTab_goesToItsOwnMove() {
    assertEquals(whole.withStart(5.seconds), whole.moved(TrimTab.Start, 5.seconds))
    assertEquals(whole.withEnd(5.seconds + FrameGrid.Frame), whole.moved(TrimTab.End, 5.seconds))
  }

  @Test
  fun at_eachTab_isItsOwnEdge() {
    val draft = TrimDraft(10.seconds, 20.seconds, 4.minutes)

    assertEquals(10.seconds, draft.at(TrimTab.Start))
    assertEquals(20.seconds - FrameGrid.Frame, draft.at(TrimTab.End))
  }

  @Test
  fun moved_endTab_keepsTheFrameItIsOnAsTheLastOneKept() {
    val moved = whole.moved(TrimTab.End, 126.seconds)

    assertEquals(126.seconds + FrameGrid.Frame, moved.draft.to)
    assertEquals(126.seconds, moved.draft.at(TrimTab.End))
  }

  @Test
  fun moved_endTabOnTheLastFrameOfTheVideo_keepsTheWholeEnd() {
    val moved = whole.moved(TrimTab.End, 4.minutes - FrameGrid.Frame)

    assertEquals(4.minutes, moved.draft.to)
    assertEquals(TabLimit.VideoEnd, moved.stop)
  }

  @Test
  fun whole_aTrimmedDraft_isNot() {
    assertFalse(TrimDraft(10.seconds, 4.minutes, 4.minutes).whole)
    assertFalse(TrimDraft(0.seconds, 20.seconds, 4.minutes).whole)
  }

  @Test
  fun withStart_betweenFrames_snapsToTheGrid() {
    val moved = whole.withStart(10.seconds + FrameGrid.Frame / 3)

    assertEquals(10.seconds, moved.draft.from)
  }

  @Test
  fun moved_eachTabAtTheEdgesOfItsReach_givesTheSameTimeWhetherAskedForFromTheStartOrTheEndAndNoUnexpectedStop() {
    val draft = TrimDraft(10.seconds, 2.minutes, 4.minutes)

    TrimTab.entries.forEach { tab ->
      val reach = draft.reach(tab)
      val first = draft.moved(tab, reach.start)
      val last = draft.moved(tab, reach.endInclusive)

      assertEquals(reach.start, first.draft.at(tab))
      assertEquals(reach.endInclusive, last.draft.at(tab))
      assertEquals(draft.moved(tab, first.draft.at(tab)).draft.at(tab), first.draft.at(tab))
      assertEquals(draft.moved(tab, last.draft.at(tab)).draft.at(tab), last.draft.at(tab))
      assertNull(first.stop)
      assertEquals(if (tab == TrimTab.End) TabLimit.VideoEnd else null, last.stop)
    }
  }
}
