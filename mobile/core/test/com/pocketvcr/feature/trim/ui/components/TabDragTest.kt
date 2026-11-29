package com.pocketvcr.feature.trim.ui.components

import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.feature.trim.ui.TabLimit
import com.pocketvcr.feature.trim.ui.TrimDraft
import com.pocketvcr.feature.trim.ui.TrimTab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

private val Length = 240.seconds
private val Minimum = TapeLimits.ShortestPart
private val Whole = TrimScale(0.seconds, Length)

// A bar of 240 px for 240 seconds, so one pixel is one second.
private const val Px = 240f

class TabDragTest {
  private val draft = TrimDraft(10.seconds, 200.seconds, Length)

  @Test
  fun move_aPlainDrag_addsUpInTimeFromTheTabsOwnTime() {
    val drag = TabDrag(draft, TrimTab.Start, Whole, Px)

    assertEquals(10.seconds, drag.at)
    assertEquals(34.seconds, drag.move(24f).at)
    assertEquals(30.seconds, drag.move(-4f).at)
  }

  @Test
  fun move_theEndTab_startsOnTheLastFrameKept() {
    val drag = TabDrag(draft, TrimTab.End, Whole, Px)

    assertEquals(200.seconds - FrameGrid.Frame, drag.at)
    assertEquals(210.seconds - FrameGrid.Frame, drag.move(10f).at)
  }

  @Test
  fun move_theStartTabAtItsStop_staysAMinimumBeforeTheEndAndAReversalMovesItAtOnce() {
    val drag = TabDrag(draft, TrimTab.Start, Whole, Px)

    assertEquals(200.seconds - Minimum, drag.move(500f).at)
    assertEquals(200.seconds - Minimum, drag.move(30f).at)
    assertEquals(200.seconds - Minimum - 1.seconds, drag.move(-1f).at)
  }

  @Test
  fun move_theEndTabAtItsStop_staysAMinimumAfterTheStartAndAReversalMovesItAtOnce() {
    val drag = TabDrag(draft, TrimTab.End, Whole, Px)

    assertEquals(10.seconds + Minimum - FrameGrid.Frame, drag.move(-500f).at)
    assertEquals(10.seconds + Minimum - FrameGrid.Frame, drag.move(-20f).at)
    assertEquals(11.seconds + Minimum - FrameGrid.Frame, drag.move(1f).at)
  }

  @Test
  fun move_pastTheEndOfTheVideo_stopsOnItsLastFrame() {
    val drag = TabDrag(draft, TrimTab.End, Whole, Px)

    assertEquals(Length - FrameGrid.Frame, drag.move(500f).at)
    assertEquals(Length - FrameGrid.Frame - 5.seconds, drag.move(-5f).at)
  }

  @Test
  fun move_pastTheStartOfTheVideo_stopsAtZero() {
    val drag = TabDrag(draft, TrimTab.Start, Whole, Px)

    assertEquals(0.seconds, drag.move(-500f).at)
    assertEquals(3.seconds, drag.move(3f).at)
  }

  @Test
  fun move_acrossTheRightEdgeOfTheCloseUp_stopsAtTheEdge() {
    val close = TrimScale(105.seconds, 30.seconds)
    val drag = TabDrag(draft.copy(from = 0.seconds, to = Length), TrimTab.End, close, 300f)

    assertEquals(135.seconds, drag.at)
    assertEquals(135.seconds, drag.move(50f).at)
    assertEquals(134.seconds, drag.move(-10f).at)
  }

  @Test
  fun move_acrossTheLeftEdgeOfTheCloseUp_stopsAtTheEdge() {
    val close = TrimScale(105.seconds, 30.seconds)
    val drag = TabDrag(draft.copy(from = 0.seconds, to = Length), TrimTab.Start, close, 300f)

    assertEquals(105.seconds, drag.at)
    assertEquals(105.seconds, drag.move(-50f).at)
    assertEquals(106.seconds, drag.move(10f).at)
  }

  @Test
  fun move_aTabBothAnEdgeAndAStopHold_takesTheNearerOne() {
    val close = TrimScale(105.seconds, 30.seconds)
    val drag = TabDrag(draft.copy(from = 100.seconds, to = 130.seconds), TrimTab.Start, close, 300f)

    assertEquals(130.seconds - Minimum, drag.move(5000f).at)
  }

  @Test
  fun move_tabWhoseReachDoesNotMeetTheCloseUp_isHeldWhereItIs() {
    val close = TrimScale(10.seconds, 30.seconds)
    val parked = draft.copy(from = 0.seconds, to = 11.seconds)
    val drag = TabDrag(parked, TrimTab.Start, close, 300f)

    assertEquals(0.seconds, drag.at)
    assertEquals(0.seconds, drag.move(10f).at)
    assertEquals(0.seconds, drag.move(-30f).at)
  }

  @Test
  fun move_theStartTabPushedOnAtItsStop_saysTheMinimumAndAReversalDoesNot() {
    val drag = TabDrag(draft, TrimTab.Start, Whole, Px)

    assertEquals(DraggedTab(200.seconds - Minimum, TabLimit.Minimum), drag.move(500f))
    assertEquals(DraggedTab(200.seconds - Minimum, TabLimit.Minimum), drag.move(1f))
    assertNull(drag.move(-1f).stop)
  }

  @Test
  fun move_theEndTabPushedOnAtItsStop_saysTheMinimum() {
    val drag = TabDrag(draft, TrimTab.End, Whole, Px)

    assertEquals(DraggedTab(10.seconds + Minimum - FrameGrid.Frame, TabLimit.Minimum), drag.move(-500f))
  }

  @Test
  fun move_theEndTabPushedOnAtTheEndOfTheVideo_saysTheVideosEnd() {
    val drag = TabDrag(draft, TrimTab.End, Whole, Px)

    assertEquals(DraggedTab(Length - FrameGrid.Frame, TabLimit.VideoEnd), drag.move(500f))
  }

  @Test
  fun move_theStartTabPushedOnAtTheStartOfTheVideo_saysNoStop() {
    val drag = TabDrag(draft, TrimTab.Start, Whole, Px)

    assertEquals(DraggedTab(0.seconds), drag.move(-500f))
  }

  @Test
  fun move_aTabThatComesToRestOnItsStop_saysNoStopUntilItIsPushedOn() {
    val drag = TabDrag(draft, TrimTab.Start, Whole, Px)

    assertEquals(DraggedTab(200.seconds - Minimum), drag.move((200 - 10 - Minimum.inWholeSeconds).toFloat()))
    assertEquals(TabLimit.Minimum, drag.move(1f).stop)
  }

  @Test
  fun move_aBarWithNoWidth_holdsTheTabWhereItIs() {
    listOf(0f, -40f, Float.NaN).forEach { width ->
      val drag = TabDrag(draft, TrimTab.Start, Whole, width)

      assertEquals(DraggedTab(10.seconds), drag.move(24f))
      assertEquals(DraggedTab(10.seconds), drag.move(0f))
    }
  }

  @Test
  fun move_anAmountThatIsNoNumber_holdsTheTabWhereItIs() {
    val drag = TabDrag(draft, TrimTab.Start, Whole, Px)

    assertEquals(DraggedTab(10.seconds), drag.move(Float.NaN))
    assertEquals(DraggedTab(10.seconds), drag.move(Float.POSITIVE_INFINITY))
  }

  @Test
  fun move_aBarWithNoSpan_holdsTheTabWhereItIs() {
    val unknown = TrimDraft.whole(0.seconds)
    val drag = TabDrag(unknown, TrimTab.End, TrimScale.of(0.seconds, 0.seconds, 0f), Px)

    assertEquals(unknown.at(TrimTab.End), drag.move(24f).at)
  }

  @Test
  fun move_pushedOnAtAnEdgeOfTheCloseUp_saysNoStop() {
    val close = TrimScale(105.seconds, 30.seconds)
    val drag = TabDrag(draft.copy(from = 0.seconds, to = Length), TrimTab.End, close, 300f)

    assertEquals(DraggedTab(135.seconds), drag.move(5000f))
  }
}
