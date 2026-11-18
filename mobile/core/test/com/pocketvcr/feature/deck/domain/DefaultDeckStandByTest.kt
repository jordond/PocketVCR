package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Two videos of 2 and 5 minutes, so the second starts at 2 minutes. */
private val Two: List<PartToPlay> =
  listOf(2.minutes, 5.minutes).mapIndexed { i, length ->
    PartToPlay.original(wholeVideo(PartId("p$i"), DefaultDeckTestBase.Video, length))
  }

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultDeckStandByTest : DefaultDeckTestBase() {
  private val Rig.playEngaged: Int
    get() = events.count { it is DeckEvent.PlayEngaged }

  @Test
  fun standBy_whilePlaying_pauses() =
    runTest {
      val rig = loaded()
      rig.deck.play()
      settle(Timings.playStart)

      rig.deck.standBy()
      runCurrent()

      assertEquals(Transport.Paused, rig.transport)
      assertFalse(rig.player.state.value.playing)
    }

  @Test
  fun standBy_whileSearching_pauses() =
    runTest {
      val rig = loaded()
      rig.deck.play()
      settle(Timings.playStart)
      rig.deck.fastForward()
      settle()

      rig.deck.standBy()
      runCurrent()

      assertEquals(Transport.Paused, rig.transport)
    }

  @Test
  fun standBy_whilePaused_staysPaused() =
    runTest {
      val rig = loaded()
      rig.deck.play()
      settle(Timings.playStart)
      rig.deck.pause()
      runCurrent()

      rig.deck.standBy()
      runCurrent()

      assertEquals(Transport.Paused, rig.transport)
    }

  @Test
  fun standBy_whileStopped_staysStopped() =
    runTest {
      val rig = loaded()

      rig.deck.standBy()
      settle()

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(0, rig.playEngaged)
    }

  @Test
  fun standBy_duringAnIndexWindFromPlay_landsOnTheMarkAndDoesNotPlay() =
    runTest {
      val rig = loaded(parts = Two)
      rig.deck.play()
      settle(Timings.playStart)
      rig.deck.indexForward()
      runCurrent()
      assertEquals(Transport.FastForward, rig.transport)

      rig.deck.standBy()
      settle(Timings.fullWind)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(2.minutes, rig.deck.state.value.counter)
      assertFalse(rig.player.state.value.playing)
      assertEquals(1, rig.playEngaged)
      assertEquals(listOf(DeckEvent.Index(1, thenPlay = false)), rig.events.filterIsInstance<DeckEvent.Index>())
    }

  @Test
  fun standBy_duringTheRewindBeforeAPlayAtTheEndOfTheTape_restsAtTheStart() =
    runTest {
      val rig = loaded()
      rig.deck.fastForward()
      settle(Timings.fullWind * 2)
      rig.deck.play()
      runCurrent()
      assertEquals(Transport.Rewind, rig.transport)

      rig.deck.standBy()
      settle(Timings.fullWind * 2)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(Duration.ZERO, rig.deck.state.value.counter)
      assertFalse(rig.player.state.value.playing)
      assertEquals(0, rig.playEngaged)
    }

  @Test
  fun standBy_afterAPlayPressedDuringATransition_dropsThePlay() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = false))
      rig.deck.play()
      settle(Timings.playStart)
      rig.deck.stop()
      runCurrent()

      rig.deck.play()
      rig.deck.standBy()
      settle()

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(1, rig.playEngaged)
    }

  @Test
  fun play_afterAStandByDuringAWind_playsAsAsked() =
    runTest {
      val rig = loaded(parts = Two)
      rig.deck.play()
      settle(Timings.playStart)
      rig.deck.indexForward()
      runCurrent()
      rig.deck.standBy()
      settle(Timings.fullWind)

      rig.deck.play()
      settle(Timings.playStart)

      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.player.state.value.playing)
    }

  @Test
  fun standBy_whileInReview_pauses() =
    runTest {
      val rig = loaded()
      rig.deck.play()
      settle(Timings.playStart)
      rig.deck.rewind()
      settle()
      assertEquals(Transport.Review, rig.transport)

      rig.deck.standBy()
      runCurrent()

      assertEquals(Transport.Paused, rig.transport)
      assertNull(rig.player.state.value.shuttleRate)
      assertFalse(rig.player.state.value.playing)
    }

  @Test
  fun standBy_duringAPlainWind_letsItRunToTheEndAndRestThere() =
    runTest {
      val rig = loaded()
      rig.deck.fastForward()
      runCurrent()
      assertEquals(Transport.FastForward, rig.transport)

      rig.deck.standBy()
      runCurrent()
      assertEquals(Transport.FastForward, rig.transport)
      settle(Timings.fullWind * 2)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(TapeLength, rig.deck.state.value.counter)
      assertEquals(0, rig.playEngaged)
    }

  @Test
  fun standBy_duringTheAutoRewind_restsAtTheStartAndDoesNotPlay() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true, autoRewind = true))
      rig.player.emit(TapePlayerEvent.Ended(TapeLength))
      settle(Timings.stop + 1.seconds)
      assertEquals(Transport.Rewind, rig.transport)

      rig.deck.standBy()
      settle(Timings.fullWind * 2)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(Duration.ZERO, rig.deck.state.value.counter)
      assertFalse(rig.player.state.value.playing)
      assertEquals(1, rig.playEngaged)
    }

  @Test
  fun standBy_aSecondTimeDuringAWind_stillLandsOnTheMarkAndDoesNotPlay() =
    runTest {
      val rig = loaded(parts = Two)
      rig.deck.play()
      settle(Timings.playStart)
      rig.deck.indexForward()
      runCurrent()
      rig.deck.standBy()
      settle(Timings.windTick)
      assertEquals(Transport.FastForward, rig.transport)

      rig.deck.standBy()
      settle(Timings.fullWind)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(2.minutes, rig.deck.state.value.counter)
      assertEquals(1, rig.playEngaged)
    }

  @Test
  fun standBy_whileTheTapeLoads_leavesItStoppedThoughTheSettingSaysPlay() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = true))
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      settle(Timings.loadLand)
      assertEquals(Transport.Loading, rig.transport)

      rig.deck.standBy()
      settle()

      assertNull(inserting.await())
      assertEquals(Transport.Stopped, rig.transport)
      assertFalse(rig.player.state.value.playing)
      assertEquals(0, rig.playEngaged)
    }

  @Test
  fun standBy_whileEmpty_leavesATapeLoadedAfterItStopped() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = true))
      rig.deck.standBy()
      runCurrent()

      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      settle()

      assertNull(inserting.await())
      assertEquals(Transport.Stopped, rig.transport)
      assertFalse(rig.player.state.value.playing)
      assertEquals(0, rig.playEngaged)
    }

  @Test
  fun endStandBy_whileTheTapeLoads_playsItAsTheSettingSays() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = true))
      rig.deck.standBy()
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      settle(Timings.loadLand)

      rig.deck.endStandBy()
      settle()

      assertNull(inserting.await())
      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun endStandBy_afterAStandByWhileTheTapeLoads_playsItAndDoesNotPauseItAfterwards() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = true))
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      settle(Timings.loadLand)
      rig.deck.standBy()

      rig.deck.endStandBy()
      settle()

      assertNull(inserting.await())
      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.player.state.value.playing)
      assertFalse(DeckEvent.Paused in rig.events)
    }

  @Test
  fun endStandBy_beforeTheDeckCameToTheStandBy_leavesAPlayRunning() =
    runTest {
      val rig = loaded()
      rig.deck.play()
      runCurrent()
      rig.deck.standBy()

      rig.deck.endStandBy()
      settle()

      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun endStandBy_afterAPlayPressedWhileTheTapeLoads_playsAsThePlayAsked() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = false))
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      settle(Timings.loadLand)
      assertEquals(Transport.Loading, rig.transport)
      rig.deck.play()
      rig.deck.standBy()

      rig.deck.endStandBy()
      settle()

      assertNull(inserting.await())
      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.player.state.value.playing)
    }

  @Test
  fun index_toAVideoAfterAStandBy_endsTheStandBy() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = true))
      rig.deck.standBy()
      rig.deck.index(0)
      runCurrent()

      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      settle()

      assertNull(inserting.await())
      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun eject_afterAStandBy_endsTheStandBy() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = true))
      rig.deck.standBy()
      rig.deck.eject()
      runCurrent()

      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      settle()

      assertNull(inserting.await())
      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun holdSearch_letGoAfterAStandBy_doesNotEndIt() =
    runTest {
      val rig = loaded()
      rig.deck.play()
      settle(Timings.playStart)
      rig.deck.fastForward()
      rig.deck.holdSearch(true)
      runCurrent()

      rig.deck.standBy()
      rig.deck.holdSearch(false)
      rig.deck.releaseSearch()
      settle()

      assertEquals(Transport.Paused, rig.transport)
      assertFalse(rig.player.state.value.playing)
    }

  @Test
  fun endStandBy_afterATapeLoadedStopped_leavesItStopped() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = true))
      rig.deck.standBy()
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      settle()
      assertNull(inserting.await())

      rig.deck.endStandBy()
      settle()

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(0, rig.playEngaged)
    }

  @Test
  fun play_afterAStandByWhileTheTapeLoaded_plays() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = true))
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      settle(Timings.loadLand)
      rig.deck.standBy()
      settle()
      assertNull(inserting.await())

      rig.deck.play()
      settle(Timings.playStart)

      assertEquals(Transport.Playing, rig.transport)
    }
}
