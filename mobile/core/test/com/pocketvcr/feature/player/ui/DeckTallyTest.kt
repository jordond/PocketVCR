package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.DurationBucket
import com.pocketvcr.core.model.deck.Transport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class DeckTallyTest {
  private val time = TestTimeSource()
  private val tally = DeckTally(time)

  @Test
  fun finish_whenTheTapeNeverPlayed_isNoSitting() {
    tally.onTransport(Transport.Loading)
    tally.onTransport(Transport.Stopped)
    tally.onTransport(Transport.Rewind)

    assertNull(tally.finish())
  }

  @Test
  fun finish_countsEachEntryIntoAModeAndTheTimeSpentPlaying() {
    tally.onTransport(Transport.Playing)
    time += 40.seconds
    tally.onTransport(Transport.Paused)
    time += 10.minutes
    tally.onTransport(Transport.Playing)
    time += 30.seconds
    tally.onTransport(Transport.Review)
    tally.onTransport(Transport.Playing)
    tally.onTransport(Transport.Cue)
    tally.onTransport(Transport.Stopped)
    tally.onTransport(Transport.Rewind)
    tally.onTransport(Transport.Stopped)
    tally.onTransport(Transport.FastForward)
    tally.onTransport(Transport.FastForward)
    tally.remoteOpened()

    assertEquals(
      AnalyticsEvent.DeckSession(
        // Seventy seconds of play: the ten minutes paused are not watched.
        watched = DurationBucket.UnderTwoMinutes,
        reachedEnd = false,
        rewinds = 1,
        fastForwards = 1,
        pictureSearches = 2,
        pauses = 1,
        fullscreenUsed = false,
        remoteOpened = true,
      ),
      tally.finish(),
    )
  }

  @Test
  fun finish_whileStillPlaying_countsThePlayUpToNow() {
    tally.onTransport(Transport.Playing)
    time += 3.minutes

    assertEquals(DurationBucket.UnderTenMinutes, tally.finish()?.watched)
  }

  @Test
  fun tapeEnd_forwardsOrBackwards_isWatchedToTheEndOnlyForwards() {
    tally.onTransport(Transport.Playing)
    tally.onTransport(Transport.Rewind)
    tally.onTapeEnd()
    assertEquals(false, tally.finish()?.reachedEnd)

    tally.onTransport(Transport.Playing)
    tally.onTapeEnd()
    tally.fullscreenUsed()
    val sitting = tally.finish()
    assertEquals(true, sitting?.reachedEnd)
    assertEquals(true, sitting?.fullscreenUsed)
  }

  @Test
  fun finish_twice_isOneSitting() {
    tally.onTransport(Transport.Playing)

    tally.finish()

    assertNull(tally.finish())
  }

  @Test
  fun lookTally_namesWhatMoved_onceAndThenStartsAgain() {
    val look = LookTally()
    assertNull(look.finish())

    look.wear = true
    look.format = true

    assertEquals(
      AnalyticsEvent.LookSaved(
        tracking = false,
        wear = true,
        speed = false,
        shape = false,
        glass = false,
        hiss = false,
        format = true,
        resetUsed = false,
      ),
      look.finish(),
    )
    assertNull(look.finish())
  }
}
