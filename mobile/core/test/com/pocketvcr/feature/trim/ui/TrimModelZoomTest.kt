package com.pocketvcr.feature.trim.ui

import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class TrimModelZoomTest : TrimModelTestBase() {
  @Test
  fun toggleZoom_whilePlaying_takesNoPicturesUntilItPauses() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.playPause()
      runCurrent()

      model.toggleZoom()
      runCurrent()
      assertTrue(player.framesAsked.isEmpty())
      assertTrue(model.state.value.zoomed)

      model.playPause()
      runCurrent()

      assertEquals(1, player.framesAsked.size)
      assertEquals(Trim.CloseUpFrames, model.state.value.frames.size)
    }

  @Test
  fun toggleZoom_longVideo_windowsThirtySecondsRoundThePlaceAndTakesEightFrames() =
    test {
      val model = open(shelve(), at = 120.seconds)

      model.toggleZoom()
      runCurrent()

      val state = model.state.value
      assertTrue(state.zoomed)
      assertEquals(105.seconds, state.windowStart)
      assertEquals(135.seconds, state.windowEnd)
      assertEquals(Status.CloseUp, state.status)
      assertEquals(1, player.framesAsked.size)
      assertEquals(Trim.CloseUpFrames, player.framesAsked.single().size)
      assertEquals(Trim.CloseUpFrames, state.frames.size)
      assertTrue(player.framesAsked.single().all { it >= 105.seconds && it <= 135.seconds })
    }

  @Test
  fun toggleZoom_placeNearTheStart_windowStartsAtZero() =
    test {
      val model = open(shelve(), at = 4.seconds)

      model.toggleZoom()

      assertEquals(0.seconds, model.state.value.windowStart)
    }

  @Test
  fun toggleZoom_placeNearTheEnd_windowEndsAtTheEnd() =
    test {
      val model = open(shelve(), at = 4.minutes)

      model.toggleZoom()

      assertEquals(4.minutes, model.state.value.windowEnd)
    }

  @Test
  fun toggleZoom_videoOfThirtySecondsOrLess_hasNoCloseUp() =
    test {
      val model = open(shelve(length = 30.seconds))

      model.toggleZoom()

      assertFalse(model.state.value.canZoom)
      assertFalse(model.state.value.zoomed)
      assertTrue(player.framesAsked.isEmpty())
    }

  @Test
  fun toggleZoom_videoJustOverThirtySeconds_hasOne() =
    test {
      val model = open(shelve(length = 31.seconds))

      assertTrue(model.state.value.canZoom)
    }

  @Test
  fun toggleZoom_placeLeavesTheWindow_movesItAndTakesTheFramesAgain() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()

      model.moveTo(200.seconds)
      runCurrent()

      assertEquals(185.seconds, model.state.value.windowStart)
      assertEquals(2, player.framesAsked.size)
      assertEquals(Trim.CloseUpFrames, model.state.value.frames.size)
      assertTrue(
        model.state.value.frames
          .all { it.at >= 185.seconds },
      )
    }

  @Test
  fun toggleZoom_placeStaysInTheWindow_framesAreNotTakenAgain() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()

      model.moveTo(125.seconds)
      model.moveTo(110.seconds)
      runCurrent()

      assertEquals(1, player.framesAsked.size)
      assertEquals(105.seconds, model.state.value.windowStart)
    }

  @Test
  fun toggleZoom_windowMoves_theOldPicturesAreLetGoOnceTheyAreNotDrawn() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()
      assertTrue(player.framesClosed.isEmpty())

      model.moveTo(200.seconds)
      runCurrent()
      advanceUntilIdle()

      assertEquals(Trim.CloseUpFrames, player.framesClosed.size)
    }

  @Test
  fun toggleZoom_aFrameThatCannotBeRead_leavesItsCellEmpty() =
    test {
      val model = open(shelve(), at = 120.seconds)
      player.framesMissing = setOf(frameTimes(105.seconds)[3])

      model.toggleZoom()
      runCurrent()

      assertEquals(Trim.CloseUpFrames - 1, model.state.value.frames.size)
    }

  @Test
  fun toggleZoom_off_clearsTheFramesAndTheClosedUpStatus() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()

      model.toggleZoom()
      runCurrent()
      advanceUntilIdle()

      assertFalse(model.state.value.zoomed)
      assertTrue(
        model.state.value.frames
          .isEmpty(),
      )
      assertEquals(Status.Whole, model.state.value.status)
      assertEquals(Trim.CloseUpFrames, player.framesClosed.size)
    }

  @Test
  fun toggleZoom_withATrim_keepsTheDraftAndTheClipThePlayerHolds() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.stamp(Tab.Start)

      model.toggleZoom()
      runCurrent()

      assertEquals(120.seconds, model.draft().from)
      assertEquals(1, player.clips.size)
    }

  @Test
  fun moveTab_dragsAcrossTheRightEdgeOfTheCloseUp_stopAtTheEdgeAndTheWindowStaysPut() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()
      model.beginScrub()

      model.moveTab(Tab.End, 130.seconds)
      model.moveTab(Tab.End, 136.seconds)
      model.moveTab(Tab.End, 150.seconds)
      runCurrent()

      assertEquals(105.seconds, model.state.value.windowStart)
      assertEquals(135.seconds, model.draft().at(Tab.End))
      assertEquals(135.seconds, model.state.value.place)
      model.endScrub()
      assertEquals(105.seconds, model.state.value.windowStart)
    }

  @Test
  fun moveTab_dragsAcrossTheLeftEdgeOfTheCloseUp_stopAtTheEdgeAndTheWindowStaysPut() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()
      model.beginScrub()

      model.moveTab(Tab.Start, 110.seconds)
      model.moveTab(Tab.Start, 104.seconds)
      model.moveTab(Tab.Start, 90.seconds)
      runCurrent()

      assertEquals(105.seconds, model.state.value.windowStart)
      assertEquals(105.seconds, model.draft().from)
      assertEquals(105.seconds, model.state.value.place)
      model.endScrub()
      assertEquals(105.seconds, model.state.value.windowStart)
    }

  @Test
  fun moveTab_heldTabWhoseReleaseFindsThePlaceOutsideTheWindow_movesTheWindowOnRelease() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()
      model.beginScrub()
      model.moveTab(Tab.End, 130.seconds)

      model.moveTo(200.seconds)
      runCurrent()
      assertEquals(105.seconds, model.state.value.windowStart)
      model.endScrub()
      runCurrent()

      assertEquals(185.seconds, model.state.value.windowStart)
    }

  @Test
  fun nudge_aTabAcrossTheWindowsEdge_theWindowStillFollowsThePicture() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()

      model.nudge(Tab.Start, Way.On)
      runCurrent()

      assertEquals(1.seconds, model.state.value.place)
      assertEquals(0.seconds, model.state.value.windowStart)
    }

  @Test
  fun moveTab_aDragWithTheBarNotZoomed_goesWhereTheFingerSaysAndHasNoWindow() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.beginScrub()

      model.moveTab(Tab.Start, 50.seconds)
      model.moveTab(Tab.Start, 200.seconds)
      model.endScrub()
      runCurrent()

      assertFalse(model.state.value.zoomed)
      assertEquals(200.seconds, model.draft().from)
      assertEquals(200.seconds, model.state.value.place)
      assertTrue(player.framesAsked.isEmpty())
    }

  @Test
  fun moveTab_aParkedTabOutsideTheCloseUpHeldAtItsOwnTime_staysWhereItIsAndTheWindowStaysPut() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()
      val parked = model.draft().at(Tab.End)
      model.beginScrub()

      model.moveTab(Tab.End, parked)
      runCurrent()

      assertEquals(parked, model.draft().at(Tab.End))
      assertEquals(105.seconds, model.state.value.windowStart)
    }

  @Test
  fun moveTab_aParkedTabOutsideTheCloseUpDraggedIn_landsInsideTheWindowWhichStaysPut() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()
      model.beginScrub()

      model.moveTab(Tab.End, 135.seconds)
      model.moveTab(Tab.End, 130.seconds)
      model.endScrub()
      runCurrent()

      assertEquals(130.seconds, model.draft().at(Tab.End))
      assertEquals(105.seconds, model.state.value.windowStart)
      assertEquals(130.seconds, model.state.value.place)
    }

  @Test
  fun release_afterTheWindowMovedAndBeforeTheGraceIsOver_closesEachFrameOnce() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()
      model.moveTo(30.seconds)
      runCurrent()

      model.release()
      advanceUntilIdle()

      assertEquals(Trim.CloseUpFrames * 2, player.framesClosed.size)
      assertEquals(player.framesClosed.size, player.framesClosed.toSet().size)
    }

  @Test
  fun release_withFramesHeld_closesThem() =
    test {
      val model = open(shelve(), at = 120.seconds)
      model.toggleZoom()
      runCurrent()

      model.release()

      assertEquals(Trim.CloseUpFrames, player.framesClosed.size)
    }

  @Test
  fun frameTimes_aWindow_areTheMiddlesOfEqualCellsOnTheFrameGrid() {
    val times = frameTimes(100.seconds)

    assertEquals(Trim.CloseUpFrames, times.size)
    assertTrue(times.first() > 100.seconds && times.last() < 130.seconds)
    assertEquals(times.sorted(), times)
  }

  @Test
  fun windowAround_aPlace_isCenteredAndKeptInsideTheVideo() {
    assertEquals(105.seconds, windowAround(120.seconds, 4.minutes))
    assertEquals(0.seconds, windowAround(3.seconds, 4.minutes))
    assertEquals(210.seconds, windowAround(4.minutes, 4.minutes))
    assertEquals(0.seconds, windowAround(10.seconds, 20.seconds))
  }
}
