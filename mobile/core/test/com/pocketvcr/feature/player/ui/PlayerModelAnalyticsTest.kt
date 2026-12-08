package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.CountBucket
import com.pocketvcr.core.model.analytics.DurationBucket
import com.pocketvcr.core.model.analytics.counted
import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.media.MediaError
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

class PlayerModelAnalyticsTest : PlayerModelTestBase() {
  @Test
  fun firstPlay_countsTheTapePlayedOnceAsTheFirstEver() =
    test {
      model()

      become(Transport.Playing)
      become(Transport.Paused)
      become(Transport.Playing)

      assertEquals(
        listOf(AnalyticsEvent.TapePlayed(first = true, videos = CountBucket.of(1))),
        analytics.all<AnalyticsEvent.TapePlayed>(),
      )
    }

  @Test
  fun firstPlay_afterAnotherTapeWasPlayed_isNotTheFirstEver() =
    test {
      model()
      become(Transport.Playing)
      analytics.events.clear()
      model()

      become(Transport.Stopped)
      become(Transport.Playing)

      assertEquals(
        listOf(AnalyticsEvent.TapePlayed(first = false, videos = CountBucket.of(1))),
        analytics.all<AnalyticsEvent.TapePlayed>(),
      )
    }

  @Test
  fun deckFailing_countsThePlaybackFailedWithItsKind() =
    test {
      model()

      deck.emit(DeckEvent.Failed(MediaError.Unreadable))
      runCurrent()

      assertEquals(
        listOf(AnalyticsEvent.PlaybackFailed(MediaError.Unreadable.counted)),
        analytics.all<AnalyticsEvent.PlaybackFailed>(),
      )
    }

  @Test
  fun insertFailing_countsThePlaybackFailedWithItsKind() =
    test {
      deck.insertError = MediaError.NoSpace

      model()

      assertEquals(
        listOf(AnalyticsEvent.PlaybackFailed(MediaError.NoSpace.counted)),
        analytics.all<AnalyticsEvent.PlaybackFailed>(),
      )
    }

  @Test
  fun eject_afterAPlay_countsTheSittingOnce() =
    test {
      val model = model()
      become(Transport.Playing)
      clock += 2.minutes
      become(Transport.Paused)
      model.fullscreen(true)
      model.fullscreen(false)
      model.remote(true)

      model.eject()
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.DeckSession(
            watched = DurationBucket.of(2.minutes),
            reachedEnd = false,
            rewinds = 0,
            fastForwards = 0,
            pictureSearches = 0,
            pauses = 1,
            fullscreenUsed = true,
            remoteOpened = true,
          ),
        ),
        analytics.all<AnalyticsEvent.DeckSession>(),
      )
    }

  @Test
  fun eject_withNoPlay_countsNoSitting() =
    test {
      val model = model()

      model.eject()
      runCurrent()

      assertEquals(emptyList(), analytics.all<AnalyticsEvent.DeckSession>())
    }

  @Test
  fun remote_putAwayAfterAChange_countsWhatMovedOnce() =
    test {
      val model = model()
      model.remote(true)
      model.setTracking(0.5f)
      model.setTapeSpeed(TapeSpeed.EP)

      model.remote(false)
      model.remote(true)
      model.remote(false)

      assertEquals(
        listOf(
          AnalyticsEvent.LookSaved(
            tracking = true,
            wear = false,
            speed = true,
            shape = false,
            glass = false,
            hiss = false,
            format = false,
            resetUsed = false,
          ),
        ),
        analytics.all<AnalyticsEvent.LookSaved>(),
      )
    }

  @Test
  fun pictureControls_closedAfterAChange_countsWhatMoved() =
    test {
      val model = model()
      model.pictureControls(true)
      model.setTvGlass(false)
      model.resetLook()

      model.pictureControls(false)

      assertEquals(
        listOf(
          AnalyticsEvent.LookSaved(
            tracking = false,
            wear = false,
            speed = false,
            shape = false,
            glass = true,
            hiss = false,
            format = false,
            resetUsed = true,
          ),
        ),
        analytics.all<AnalyticsEvent.LookSaved>(),
      )
    }

  @Test
  fun pictureControls_closedAfterTheHissMoved_countsTheHiss() =
    test {
      val model = model()
      model.pictureControls(true)
      model.setTapeHiss(false)

      model.pictureControls(false)

      assertEquals(
        listOf(
          AnalyticsEvent.LookSaved(
            tracking = false,
            wear = false,
            speed = false,
            shape = false,
            glass = false,
            hiss = true,
            format = false,
            resetUsed = false,
          ),
        ),
        analytics.all<AnalyticsEvent.LookSaved>(),
      )
    }

  @Test
  fun eject_withTheRemoteStillOut_countsWhatMovedAsThePlayerCloses() =
    test {
      val model = model()
      model.remote(true)
      model.setWear(0.4f)

      model.eject()
      runCurrent()

      assertEquals(
        listOf(AnalyticsEvent.LookSaved(false, true, false, false, false, false, false, false)),
        analytics.all<AnalyticsEvent.LookSaved>(),
      )
    }
}
