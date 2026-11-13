package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.deck.Direction
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.platform.media.TapeEdge
import app.bekindrewind.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import app.bekindrewind.core.domain.deck.Settle as ServoSettle

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultDeckWindTest : DefaultDeckTestBase() {
  @Test
  fun play_atTheEndOfTheTape_rewindsThenPlays() =
    runTest {
      val rig = loaded()
      rig.deck.fastForward()
      settle(Timings.fullWind * 2)
      assertEquals(TapeLength, rig.deck.state.value.counter)

      rig.deck.play()
      runCurrent()
      assertEquals(Transport.Rewind, rig.transport)
      settle(Timings.fullWind + Timings.playStart)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(Duration.ZERO, rig.player.seeks.last())
      assertTrue(rig.player.state.value.playing)
    }

  @Test
  fun fastForward_duringTheAutoRewind_windsToTheEndAndPlayThenRewindsAndPlays() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true, autoRewind = true))
      rig.player.emit(TapePlayerEvent.Ended(TapeLength))
      settle(Timings.stop + 1.seconds)
      assertEquals(Transport.Rewind, rig.transport)

      rig.deck.fastForward()
      settle(Timings.fullWind * 2)
      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(TapeLength, rig.deck.state.value.counter)

      rig.deck.play()
      settle(Timings.fullWind + Timings.playStart)

      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun play_duringTheStopDelayAfterTheTapeEnd_rewindsThenPlays() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true, autoRewind = true))
      rig.player.emit(TapePlayerEvent.Ended(TapeLength))
      runCurrent()
      advanceTimeBy(Timings.stop / 2)

      rig.deck.play()
      settle(Timings.stop + Timings.fullWind + Timings.playStart)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(Duration.ZERO, rig.player.seeks.last())
    }

  @Test
  fun stop_duringTheRewindBeforePlay_staysStopped() =
    runTest {
      val rig = loaded()
      rig.deck.fastForward()
      settle(Timings.fullWind * 2)
      rig.deck.play()
      settle(Timings.fullWind / 2)

      rig.deck.stop()
      settle(Timings.fullWind * 2)

      assertEquals(Transport.Stopped, rig.transport)
    }

  @Test
  fun shuttleReachedEdge_reportedWhileTheTapeIsMidway_isIgnored() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.player.moveTo(5.minutes)
      rig.deck.rewind()
      settle()

      rig.player.emit(TapePlayerEvent.ShuttleReachedEdge(TapeEdge.Start, Duration.ZERO))
      settle()

      assertEquals(Transport.Review, rig.transport)
      assertFalse(DeckEvent.TapeStart in rig.events)
    }

  @Test
  fun shuttleReachedEdge_endReportedWhileTheTapeIsMidway_isIgnored() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.player.moveTo(5.minutes)
      rig.deck.fastForward()
      settle()

      rig.player.emit(TapePlayerEvent.ShuttleReachedEdge(TapeEdge.End, TapeLength))
      settle()

      assertEquals(Transport.Cue, rig.transport)
      assertFalse(DeckEvent.TapeEnd in rig.events)
    }

  @Test
  fun ended_whilePaused_stopsAtTheEndAndRewinds() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true, autoRewind = true))
      rig.deck.pause()
      settle()

      rig.player.emit(TapePlayerEvent.Ended(TapeLength))
      settle(Timings.stop + 1.seconds)

      assertContains(rig.events, DeckEvent.TapeEnd)
      assertEquals(Transport.Rewind, rig.transport)
    }

  @Test
  fun play_pausedOnTheLastFrame_rewindsThenPlays() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true, autoRewind = false))
      rig.deck.pause()
      settle()
      rig.player.moveTo(TapeLength)
      runCurrent()

      rig.deck.play()
      runCurrent()
      assertEquals(Transport.Rewind, rig.transport)
      settle(Timings.fullWind + Timings.playStart)

      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun eject_withTheTapeAwayFromTheStart_rewindsItWithinTheEjectRewindFirst() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.player.moveTo(5.minutes)
      runCurrent()

      val ejecting = async { rig.deck.eject() }
      runCurrent()
      assertEquals(Transport.Rewind, rig.transport)
      advanceTimeBy(Timings.ejectRewind / 2)
      val counter = rig.deck.state.value.counter
      assertTrue(counter > Duration.ZERO && counter < 5.minutes, "counter was $counter")
      advanceTimeBy(Timings.ejectRewind / 2)
      runCurrent()
      assertEquals(Duration.ZERO, rig.deck.state.value.counter)
      assertEquals(Transport.Ejecting, rig.transport)

      settle(Timings.ejectUnthread + Timings.ejectUnseat)
      ejecting.await()
      assertEquals(Transport.Empty, rig.transport)
      assertContains(rig.events, DeckEvent.WindStarted(Direction.Backward))
      assertEquals(DeckEvent.Ejected, rig.events.last())
    }

  @Test
  fun eject_duringAFastForward_goesStraightIntoTheRewind() =
    runTest {
      val rig = loaded()
      rig.deck.fastForward()
      settle(Timings.fullWind / 2)

      val ejecting = async { rig.deck.eject() }
      runCurrent()
      assertEquals(Transport.Rewind, rig.transport)
      settle(Timings.ejectRewind + Timings.ejectUnthread + Timings.ejectUnseat)

      ejecting.await()
      assertEquals(Transport.Empty, rig.transport)
      assertEquals(Duration.ZERO, rig.player.seeks.last())
    }

  @Test
  fun eject_duringTheEjectRewind_lastButtonLosesToTheEject() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.player.moveTo(5.minutes)
      runCurrent()
      val ejecting = async { rig.deck.eject() }
      runCurrent()

      rig.deck.play()
      rig.deck.pause()
      settle(Timings.ejectRewind + Timings.ejectUnthread + Timings.ejectUnseat)

      ejecting.await()
      assertEquals(Transport.Empty, rig.transport)
      assertFalse(rig.player.state.value.playing)
    }

  @Test
  fun play_fromStopped_locksTheServoInForTheLockInTime() =
    runTest {
      val rig = loaded()

      rig.deck.play()
      runCurrent()
      assertTrue(rig.deck.state.value.settling)
      assertEquals(ServoSettle.LockIn, rig.deck.state.value.settle)
      advanceTimeBy(Timings.playLockIn - 1.milliseconds)
      runCurrent()
      assertTrue(rig.deck.state.value.settling)

      settle(1.milliseconds)
      assertFalse(rig.deck.state.value.settling)
      assertNull(rig.deck.state.value.settle)
      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun tapeEnd_duringTheLockIn_leavesNoSettle() =
    runTest {
      val rig = loaded()
      rig.deck.play()
      runCurrent()
      settle(Timings.playStart)
      assertEquals(ServoSettle.LockIn, rig.deck.state.value.settle)

      rig.player.emit(TapePlayerEvent.Ended(TapeLength))
      runCurrent()

      assertEquals(Transport.Stopped, rig.transport)
      assertNull(rig.deck.state.value.settle)
      assertEquals(Duration.ZERO, rig.deck.state.value.settleLength)
    }

  @Test
  fun play_fromStopped_carriesTheLockInLength() =
    runTest {
      val rig = loaded()

      rig.deck.play()
      runCurrent()

      assertEquals(Timings.playLockIn, rig.deck.state.value.settleLength)
    }

  @Test
  fun pause_duringTheLockIn_endsTheSettle() =
    runTest {
      val rig = loaded()
      rig.deck.play()
      settle(Timings.playStart)

      rig.deck.pause()
      settle(10.milliseconds)

      assertEquals(Transport.Paused, rig.transport)
      assertFalse(rig.deck.state.value.settling)
    }

  @Test
  fun pause_fromSearch_settlesThePictureForTheSearchSettleTime() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.fastForward()
      settle()

      rig.deck.pause()
      runCurrent()
      assertEquals(Transport.Paused, rig.transport)
      assertEquals(ServoSettle.Search, rig.deck.state.value.settle)

      settle(Timings.searchSettle)
      assertFalse(rig.deck.state.value.settling)
      assertEquals(Transport.Paused, rig.transport)
    }

  @Test
  fun stop_fromSearch_settlesThePictureForTheSearchSettleTime() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.rewind()
      settle()

      rig.deck.stop()
      runCurrent()
      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(ServoSettle.Search, rig.deck.state.value.settle)

      settle(Timings.searchSettle)
      assertFalse(rig.deck.state.value.settling)
    }
}
