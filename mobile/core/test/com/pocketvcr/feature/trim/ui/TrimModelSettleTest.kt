package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** A picture that stops of itself: the place is the frame on screen, and the player is put on that frame. */
internal class TrimModelSettleTest : TrimModelTestBase() {
  /** Well into the second half of a frame, where the nearest frame is the next one. */
  private val lateInTheFrame = 25.milliseconds

  @Test
  fun playPause_pausedLateInAFrame_placeIsTheFrameOnScreenAndNotTheNext() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()
      player.moveTo(31.seconds + Frame * 2 + lateInTheFrame)
      runCurrent()

      model.playPause()
      runCurrent()

      assertEquals(31.seconds + Frame * 2, model.state.value.place)
    }

  @Test
  fun playPause_pausedLateInAFrame_putsThePlayerOnThatFrameExactly() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()
      player.moveTo(31.seconds + Frame * 2 + lateInTheFrame)
      runCurrent()

      model.playPause()
      runCurrent()

      assertEquals(31.seconds + Frame * 2, player.seeks.last())
      assertEquals(model.state.value.place, player.positionNow)
    }

  @Test
  fun stamp_afterAPauseLateInAFrame_stampsTheFrameOnScreen() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()
      player.moveTo(31.seconds + Frame * 2 + lateInTheFrame)
      runCurrent()
      model.playPause()
      runCurrent()

      model.stamp(Tab.Start)

      assertEquals(31.seconds + Frame * 2, model.draft().from)
    }

  @Test
  fun stamp_whilePlayingLateInAFrame_stampsTheFrameOnScreen() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()
      player.moveTo(31.seconds + Frame * 2 + lateInTheFrame)
      runCurrent()

      model.stamp(Tab.Start)

      assertEquals(31.seconds + Frame * 2, model.draft().from)
    }

  @Test
  fun outer_onePressAfterAPauseLateInAFrame_isOneFrameOnFromTheFrameOnScreen() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()
      player.moveTo(31.seconds + Frame * 2 + lateInTheFrame)
      runCurrent()
      model.playPause()
      runCurrent()

      model.outer(Way.On)
      runCurrent()

      assertEquals(31.seconds + Frame * 3, model.state.value.place)
      assertEquals(model.state.value.place, player.positionNow)
    }

  @Test
  fun ended_theWholeClipRunsOut_putsThePlayerOnTheLastFrame() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()
      player.moveTo(4.minutes)

      player.emit(TapePlayerEvent.Ended(4.minutes))
      runCurrent()

      assertEquals(4.minutes - Frame, player.seeks.last())
      assertEquals(4.minutes - Frame, model.state.value.place)
      assertEquals(Status.VideoEnd, model.state.value.status)
    }

  @Test
  fun outer_backOnceAfterTheClipRanOut_showsTheFrameBeforeTheLast() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()
      player.moveTo(4.minutes)
      player.emit(TapePlayerEvent.Ended(4.minutes))
      runCurrent()

      model.outer(Way.Back)
      runCurrent()

      assertEquals(4.minutes - Frame * 2, model.state.value.place)
      assertEquals(model.state.value.place, player.positionNow)
    }
}
