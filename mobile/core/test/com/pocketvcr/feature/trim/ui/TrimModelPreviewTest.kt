package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.platform.media.ClipSpan
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.ui.trim.TrimTab
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class TrimModelPreviewTest : TrimModelTestBase() {
  private suspend fun TestScope.trimmed(): TrimModel {
    val model = open(shelve(), at = 114.seconds)
    model.stamp(TrimTab.Start)
    model.moveTo(126.seconds)
    model.stamp(TrimTab.End)
    return model
  }

  @Test
  fun preview_pressed_loadsTheTrimmedClipOnceAndPlaysIt() =
    test {
      val model = trimmed()

      model.preview()
      runCurrent()

      assertEquals(ClipSpan(114.seconds, 126.seconds + Frame), player.clips.last().span)
      assertEquals(2, player.clips.size)
      assertTrue(model.state.value.previewing)
      assertTrue(model.state.value.playing)
      assertEquals(TrimStatus.Previewing, model.state.value.status)
      assertEquals(114.seconds, model.state.value.place)
    }

  @Test
  fun preview_whilePlaying_placeCountsFromTheStartOfThePart() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()

      player.moveTo(3.seconds)
      runCurrent()

      assertEquals(117.seconds, model.state.value.place)
    }

  @Test
  fun preview_runsToItsEnd_stopsPausedOnTheLastFrameOfThePart() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()

      player.emit(TapePlayerEvent.Ended(12.seconds))
      runCurrent()

      val last = 126.seconds
      assertFalse(model.state.value.previewing)
      assertFalse(model.state.value.playing)
      assertEquals(last, model.state.value.place)
      assertEquals(3, player.clips.size)
      assertNull(player.clips.last().span)
      assertEquals(last, player.seeks.last())
    }

  @Test
  fun preview_ended_keyIsReleasedAndMovingAboutWorksAgain() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()
      player.emit(TapePlayerEvent.Ended(12.seconds))
      runCurrent()

      model.moveTo(40.seconds)
      runCurrent()

      assertEquals(40.seconds, model.state.value.place)
      assertEquals(3, player.clips.size)
      assertEquals(40.seconds, player.seeks.last())
    }

  @Test
  fun preview_pressedWhilePlaying_returnsToTheWholeClipAtThePlace() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()
      player.moveTo(5.seconds)
      runCurrent()

      model.preview()
      runCurrent()

      assertFalse(model.state.value.previewing)
      assertNull(player.clips.last().span)
      assertEquals(119.seconds, player.seeks.last())
      assertEquals(119.seconds, model.state.value.place)
    }

  @Test
  fun preview_playPausePressed_leavesTheRehearsalPausedAtThePlace() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()
      player.moveTo(5.seconds)
      runCurrent()

      model.playPause()
      runCurrent()

      assertFalse(model.state.value.previewing)
      assertFalse(model.state.value.playing)
      assertEquals(119.seconds, model.state.value.place)
    }

  @Test
  fun preview_tapOnTheBar_leavesTheRehearsalForThatPlace() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()

      model.moveTo(60.seconds)
      runCurrent()

      assertFalse(model.state.value.previewing)
      assertNull(player.clips.last().span)
      assertEquals(60.seconds, player.seeks.last())
      assertEquals(60.seconds, model.state.value.place)
    }

  @Test
  fun preview_anOuterKey_endsTheRehearsalPausedWhereItWasWithNoJump() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()
      player.moveTo(5.seconds)
      runCurrent()

      model.outer(TrimWay.On)
      runCurrent()

      assertFalse(model.state.value.previewing)
      assertFalse(model.state.value.playing)
      assertEquals(119.seconds, model.state.value.place)
      assertEquals(119.seconds, player.seeks.last())
    }

  @Test
  fun preview_stampWhilePlaying_endsTheRehearsalAndStampsTheFrameItWasAt() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()
      player.moveTo(10.seconds)
      runCurrent()

      model.stamp(TrimTab.End)
      runCurrent()

      assertEquals(124.seconds + Frame, model.draft().to)
      assertFalse(model.state.value.previewing)
      assertEquals(124.seconds, model.state.value.place)
    }

  @Test
  fun preview_wholeVideo_playsTheWholeSpan() =
    test {
      val model = open(shelve())

      model.preview()
      runCurrent()

      assertEquals(ClipSpan(0.seconds, 4.minutes), player.clips.last().span)
    }

  @Test
  fun preview_clipCannotBeLoaded_failsAndIsNotLeftHeld() =
    test {
      val model = trimmed()
      player.loadError = MediaError.Unsupported

      model.preview()
      runCurrent()

      assertFalse(model.state.value.previewing)
      assertEquals(TrimPhase.Failed(MediaError.Unsupported), model.state.value.phase)
    }

  @Test
  fun preview_beforeTheVideoIsReady_doesNothing() =
    test {
      val made = shelve(copied = false)
      prepare.copyGate = CompletableDeferred()
      val model = open(made)

      model.preview()
      runCurrent()

      assertFalse(model.state.value.previewing)
      assertTrue(player.clips.isEmpty())
    }

  @Test
  fun preview_searchHeld_endsTheRehearsalAndDoesNotSearch() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()

      model.search(TrimWay.On, held = true)
      runCurrent()

      assertFalse(model.state.value.previewing)
      assertNull(player.state.value.shuttleRate)
    }

  @Test
  fun background_whileRehearsing_pausesAndEndsTheRehearsal() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()

      model.background()
      runCurrent()

      assertFalse(model.state.value.previewing)
      assertFalse(model.state.value.playing)
    }

  @Test
  fun preview_runsToItsEnd_putsTheWholeClipBackAtTheLastFrameKeptAndNotAtItsStart() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()

      player.emit(TapePlayerEvent.Ended(12.seconds))
      runCurrent()

      assertNull(player.clips.last().span)
      assertEquals(126.seconds, player.clips.last().startAt)
    }

  @Test
  fun preview_interrupted_putsTheWholeClipBackAtThePlaceAndNotAtItsStart() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()
      player.moveTo(5.seconds)
      runCurrent()

      model.preview()
      runCurrent()

      assertNull(player.clips.last().span)
      assertEquals(119.seconds, player.clips.last().startAt)
    }

  @Test
  fun wholeVideo_whileRehearsing_endsTheRehearsalWhereItWasAndClearsTheTrim() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()
      player.moveTo(5.seconds)
      runCurrent()

      model.wholeVideo()
      runCurrent()

      assertFalse(model.state.value.previewing)
      assertFalse(model.state.value.playing)
      assertTrue(model.draft().whole)
      assertNull(player.clips.last().span)
      assertEquals(119.seconds, player.seeks.last())
      assertEquals(119.seconds, model.state.value.place)
    }

  @Test
  fun wholeVideo_whileRehearsingAndTheClipRunsOutMeanwhile_doesNotJumpToTheEndOfTheVideo() =
    test {
      val model = trimmed()
      model.preview()
      runCurrent()
      player.moveTo(5.seconds)
      runCurrent()

      model.wholeVideo()
      player.emit(TapePlayerEvent.Ended(12.seconds))
      runCurrent()

      assertFalse(model.state.value.previewing)
      assertEquals(119.seconds, model.state.value.place)
      assertEquals(119.seconds, player.seeks.last())
    }
}
