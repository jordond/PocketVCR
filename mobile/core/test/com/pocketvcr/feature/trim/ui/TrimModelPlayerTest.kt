package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.navigation.TrimOrigin
import com.pocketvcr.ui.trim.TrimTab
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class TrimModelPlayerTest : TrimModelTestBase() {
  @Test
  fun moveTo_aTapOnTheBar_seeksThePlayerAndSetsThePlace() =
    test {
      val model = open(shelve())

      model.moveTo(90.seconds)

      assertEquals(90.seconds, model.state.value.place)
      assertEquals(90.seconds, player.seeks.last())
    }

  @Test
  fun moveTo_pastTheLastFrame_showsTheLastFrameAndSaysThatIsTheEnd() =
    test {
      val model = open(shelve())

      model.moveTo(10.minutes)

      assertEquals(4.minutes - Frame, model.state.value.place)
      assertEquals(4.minutes - Frame, player.seeks.last())
      assertEquals(TrimStatus.VideoEnd, model.state.value.status)
    }

  @Test
  fun moveTo_beforeTheStart_isHeldAtTheStart() =
    test {
      val model = open(shelve())

      model.moveTo((-3).seconds)

      assertEquals(0.seconds, model.state.value.place)
      assertEquals(0.seconds, player.seeks.last())
    }

  @Test
  fun moveTo_beforeTheVideoIsReady_doesNothing() =
    test {
      val model = open(shelve(length = 1.seconds))

      model.moveTo(1.seconds)

      assertTrue(player.seeks.isEmpty())
    }

  @Test
  fun scrub_aDragOnTheBar_scrubsThePlayerAndSettlesOnRelease() =
    test {
      val model = open(shelve())

      model.beginScrub()
      assertTrue(player.scrubbing)
      model.moveTo(10.seconds)
      model.moveTo(20.seconds)
      model.endScrub()

      assertFalse(player.scrubbing)
      assertEquals(1, player.scrubs)
      assertEquals(20.seconds, model.state.value.place)
    }

  @Test
  fun scrub_whileScrubbing_thePlayersOwnPositionDoesNotPullThePlaceBack() =
    test {
      val model = open(shelve())
      model.beginScrub()
      model.moveTo(100.seconds)

      player.moveTo(7.seconds)
      runCurrent()

      assertEquals(100.seconds, model.state.value.place)
    }

  @Test
  fun scrub_twiceBegun_isScrubbedOnce() =
    test {
      val model = open(shelve())

      model.beginScrub()
      model.beginScrub()

      assertEquals(1, player.scrubs)
    }

  @Test
  fun endScrub_neverBegun_doesNothing() =
    test {
      val model = open(shelve())

      model.endScrub()

      assertEquals(0, player.scrubs)
    }

  @Test
  fun position_theClipPlaysOn_thePlaceFollowsIt() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()

      player.moveTo(31.seconds)
      runCurrent()

      assertEquals(31.seconds, model.state.value.place)
    }

  @Test
  fun position_pastTheVideo_isHeldAtItsEnd() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()

      player.moveTo(9.minutes)
      runCurrent()

      assertEquals(4.minutes - Frame, model.state.value.place)
    }

  @Test
  fun ended_theWholeClipRunsOut_placeIsTheLastFrameAndSaysTheEnd() =
    test {
      val model = open(shelve())
      model.playPause()

      player.emit(TapePlayerEvent.Ended(4.minutes))
      runCurrent()

      assertEquals(4.minutes - Frame, model.state.value.place)
      assertEquals(TrimStatus.VideoEnd, model.state.value.status)
    }

  @Test
  fun position_flowFlooredToATick_isCorrectedByTheExactReadingOnPause() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()

      player.moveTo(31.seconds + Frame * 2)
      runCurrent()
      assertEquals(31.seconds, model.state.value.place)

      model.playPause()
      runCurrent()

      assertEquals(31.seconds + Frame * 2, model.state.value.place)
    }

  @Test
  fun stamp_whilePlaying_takesTheExactFrameAndNotTheFlooredPlace() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()
      player.moveTo(31.seconds + Frame * 2)
      runCurrent()

      model.stamp(TrimTab.Start)

      assertEquals(31.seconds + Frame * 2, model.draft().from)
    }

  @Test
  fun seeks_twoInFlight_onlyTheNewestCompletionMovesThePlace() =
    test {
      player.deferSeeks = true
      val model = open(shelve())

      model.moveTo(10.seconds)
      model.moveTo(20.seconds)
      player.completeSeek()
      runCurrent()
      assertEquals(20.seconds, model.state.value.place)

      player.completeSeek()
      runCurrent()
      assertEquals(20.seconds, model.state.value.place)
    }

  @Test
  fun seeks_aReplacedSeekCompletingLate_doesNotPullThePlaceBack() =
    test {
      player.deferSeeks = true
      val model = open(shelve())
      model.moveTo(10.seconds)
      model.moveTo(20.seconds)

      player.completeSeek(landedAt = 10.seconds)
      player.completeSeek(landedAt = 20.seconds)
      runCurrent()

      assertEquals(20.seconds, model.state.value.place)
    }

  @Test
  fun scrub_aSeekLandingOnAnEarlySyncSampleAfterRelease_keepsThePlaceUntilTheExactSettle() =
    test {
      player.deferSeeks = true
      val model = open(shelve())
      model.beginScrub()
      model.moveTo(50.seconds)
      model.endScrub()

      player.completeSeek(landedAt = 49.seconds + Frame * 10)
      runCurrent()
      assertEquals(50.seconds, model.state.value.place)

      player.emit(TapePlayerEvent.SeekCompleted(50.seconds))
      runCurrent()
      assertEquals(50.seconds, model.state.value.place)
      model.stamp(TrimTab.Start)
      assertEquals(50.seconds, model.draft().from)
    }

  @Test
  fun playPause_paused_playsAndSaysNothingAboutPausing() =
    test {
      val model = open(shelve())

      model.playPause()
      runCurrent()

      assertTrue(model.state.value.playing)
      assertEquals(TrimStatus.Whole, model.state.value.status)
    }

  @Test
  fun playPause_playing_pausesAndSaysTheOuterKeysStepAFrame() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()

      model.playPause()
      runCurrent()

      assertFalse(model.state.value.playing)
      assertEquals(TrimStatus.Paused, model.state.value.status)
    }

  @Test
  fun outer_paused_stepsOneFrameEitherWay() =
    test {
      val model = open(shelve(), at = 10.seconds)

      model.outer(TrimWay.On)
      model.outer(TrimWay.On)
      model.outer(TrimWay.Back)

      assertEquals(listOf(1, 1, -1), player.steps)
      assertEquals(10.seconds + Frame, model.state.value.place)
      assertEquals(TrimStatus.Paused, model.state.value.status)
    }

  @Test
  fun outer_pausedAtTheEnd_staysOnTheLastFrameAndStepsBackFromIt() =
    test {
      val model = open(shelve(), at = 9.minutes)

      model.outer(TrimWay.On)

      assertEquals(4.minutes - Frame, model.state.value.place)
      assertTrue(player.steps.isEmpty())

      model.outer(TrimWay.Back)

      assertEquals(4.minutes - Frame * 2, model.state.value.place)
      assertEquals(listOf(-1), player.steps)
    }

  @Test
  fun moveTo_aTapAtTheEndOfTheBar_isTheLastFrameSoStepsAndStampsAgreeWithThePicture() =
    test {
      val model = open(shelve())

      model.moveTo(4.minutes)

      assertEquals(4.minutes - Frame, model.state.value.place)
      assertEquals(TrimStatus.VideoEnd, model.state.value.status)

      model.stamp(TrimTab.End)
      assertEquals(4.minutes, model.draft().to)

      model.outer(TrimWay.Back)
      assertEquals(4.minutes - Frame * 2, model.state.value.place)
    }

  @Test
  fun scrub_aDragThatEndsAPreviewMidDrag_endsNoScrubThePlayerNeverBegan() =
    test {
      val model = open(shelve())
      model.preview()
      runCurrent()
      assertTrue(model.state.value.previewing)

      model.beginScrub()
      model.moveTo(20.seconds)
      runCurrent()
      assertFalse(model.state.value.previewing)
      model.endScrub()

      assertEquals(0, player.scrubs)
      assertEquals(0, player.scrubEnds)
    }

  @Test
  fun preview_aSeekInFlightWhenItIsPressed_doesNotStopThePlaceFollowingThePreview() =
    test {
      val model = open(shelve())
      model.moveTab(TrimTab.Start, 20.seconds)
      model.endScrub()
      runCurrent()
      player.deferSeeks = true
      model.moveTo(30.seconds)
      runCurrent()

      model.preview()
      runCurrent()
      player.moveTo(5.seconds)
      runCurrent()

      assertEquals(25.seconds, model.state.value.place)
    }

  @Test
  fun outer_pausedAtTheStart_doesNotStepBeforeIt() =
    test {
      val model = open(shelve())

      model.outer(TrimWay.Back)

      assertEquals(0.seconds, model.state.value.place)
    }

  @Test
  fun outer_playing_jumpsFiveSecondsAndKeepsPlaying() =
    test {
      val model = open(shelve(), at = 30.seconds)
      model.playPause()
      runCurrent()

      model.outer(TrimWay.On)
      runCurrent()
      model.outer(TrimWay.Back)
      model.outer(TrimWay.Back)
      runCurrent()

      assertEquals(25.seconds, model.state.value.place)
      assertTrue(player.steps.isEmpty())
      assertTrue(model.state.value.playing)
    }

  @Test
  fun search_outerKeyHeldWhilePlaying_searchesAndReleaseEnds() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()

      model.search(TrimWay.Back, held = true)
      assertEquals(-TrimMeasures.SearchRate, player.state.value.shuttleRate)

      model.search(TrimWay.Back, held = false)
      assertNull(player.state.value.shuttleRate)
    }

  @Test
  fun search_noShuttleOnThisPlayer_isIgnored() =
    test {
      val made = shelve()
      val noShuttle = FakeTapePlayer(supportsShuttle = false, duration = FourMinutes)
      val model =
        TrimModel(
          made.id,
          made.parts[0].id,
          null,
          TrimOrigin.Shelf,
          repository,
          opening(),
          TapePlayerFactory {
            noShuttle
          },
          NoAnalytics,
        )
      runCurrent()

      model.search(TrimWay.On, held = true)

      assertNull(noShuttle.state.value.shuttleRate)
    }

  @Test
  fun release_afterASearchHeldNothing_isHarmless() =
    test {
      val model = open(shelve())

      model.search(TrimWay.On, held = false)

      assertNull(player.state.value.shuttleRate)
    }

  @Test
  fun background_whileNotPlaying_pausesAPlayerThatMayBeLoadingAgain() =
    test {
      val model = open(shelve())
      val pauses = player.pauses

      model.background()

      assertEquals(pauses + 1, player.pauses)
    }

  @Test
  fun background_whilePlaying_pauses() =
    test {
      val model = open(shelve())
      model.playPause()
      runCurrent()

      model.background()
      runCurrent()

      assertFalse(model.state.value.playing)
    }
}
