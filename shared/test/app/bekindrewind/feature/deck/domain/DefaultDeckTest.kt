package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.deck.DeckTimings
import app.bekindrewind.core.domain.deck.Direction
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.FakeTapePlayer
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.TapeEdge
import app.bekindrewind.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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

private val Video = VideoRef.File("tape.mp4")
private val TapeLength = 10.minutes
private val Timings = DeckTimings()

/** Longer than any single transition, shorter than the pause timeout. */
private val Settle = 5.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultDeckTest {
  private class Rig(
    scope: TestScope,
    var settings: DeckSettings = DeckSettings(),
    val player: FakeTapePlayer = FakeTapePlayer(duration = TapeLength),
  ) {
    val deck = DefaultDeck(player, scope.backgroundScope, scope.testScheduler.timeSource, Timings) { settings }
    val events = mutableListOf<DeckEvent>()

    init {
      scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { deck.events.toList(events) }
    }

    val transport: Transport
      get() = deck.state.value.transport
  }

  private suspend fun TestScope.loaded(
    settings: DeckSettings = DeckSettings(autoPlay = false),
    player: FakeTapePlayer = FakeTapePlayer(duration = TapeLength),
  ): Rig {
    val rig = Rig(this, settings, player)
    val inserting = async { rig.deck.insert(Video, VhsLook()) }
    advanceTimeBy(Settle)
    assertNull(inserting.await())
    return rig
  }

  private fun TestScope.settle(time: Duration = Settle) {
    advanceTimeBy(time)
    runCurrent()
  }

  @Test
  fun insert_emptyDeck_loadsThenStops() =
    runTest {
      val rig = Rig(this, DeckSettings(autoPlay = false))

      val inserting = async { rig.deck.insert(Video, VhsLook()) }
      runCurrent()
      assertEquals(Transport.Loading, rig.transport)
      settle(Timings.load)

      assertNull(inserting.await())
      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(TapeLength, rig.deck.state.value.duration)
      assertEquals(listOf(DeckEvent.Inserted, DeckEvent.Threaded), rig.events)
    }

  @Test
  fun insert_autoPlayOn_playsWhenThreaded() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.player.state.value.playing)
      assertContains(rig.events, DeckEvent.PlayEngaged)
    }

  @Test
  fun insert_unreadableVideo_returnsToEmpty() =
    runTest {
      val rig = Rig(this, player = FakeTapePlayer().apply { loadError = MediaError.Unreadable })

      val inserting = async { rig.deck.insert(Video, VhsLook()) }
      settle()

      assertEquals(MediaError.Unreadable, inserting.await())
      assertEquals(Transport.Empty, rig.transport)
      assertContains(rig.events, DeckEvent.Failed(MediaError.Unreadable))
    }

  @Test
  fun insert_deckAlreadyLoaded_isRefused() =
    runTest {
      val rig = loaded()

      val second = async { rig.deck.insert(VideoRef.File("other.mp4"), VhsLook()) }
      settle()

      assertEquals(MediaError.Busy, second.await())
      assertEquals(Video, rig.player.video)
    }

  @Test
  fun play_fromStopped_plays() =
    runTest {
      val rig = loaded()

      rig.deck.play()
      settle()

      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.player.state.value.playing)
    }

  @Test
  fun pause_whilePlaying_pausesAndPauseAgainResumes() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      rig.deck.pause()
      settle()
      assertEquals(Transport.Paused, rig.transport)
      assertFalse(rig.player.state.value.playing)

      rig.deck.pause()
      settle()
      assertEquals(Transport.Playing, rig.transport)
    }

  @Test
  fun pausedForFiveMinutes_dropsToStopped() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.pause()
      runCurrent()

      settle(Timings.pauseTimeout - 1.seconds)
      assertEquals(Transport.Paused, rig.transport)
      settle(2.seconds)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(DeckEvent.Stopped, rig.events.last())
    }

  @Test
  fun fastForward_whilePaused_stepsOneFrameAndRestartsTheTimeout() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.pause()
      settle(Timings.pauseTimeout - 1.seconds)

      rig.deck.fastForward()
      rig.deck.rewind()
      settle(2.seconds)

      assertEquals(listOf(-1), rig.player.steps)
      assertEquals(Transport.Paused, rig.transport)
    }

  @Test
  fun fastForward_whilePlaying_searchesForwardAtTheTapRate() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      rig.deck.fastForward()
      settle()

      assertEquals(Transport.Cue, rig.transport)
      assertEquals(Timings.searchRate, rig.deck.state.value.searchRate)
      assertEquals(Timings.searchRate, rig.player.state.value.shuttleRate)
      assertContains(rig.events, DeckEvent.SearchStarted(Direction.Forward))
    }

  @Test
  fun setLook_severalInARow_leavesThePlayerWithTheLast() =
    runTest {
      val rig = loaded()

      rig.deck.setLook(VhsLook(wear = 0.2f))
      rig.deck.setLook(VhsLook(wear = 0.6f))
      rig.deck.setLook(VhsLook(wear = 0.9f))
      runCurrent()

      assertEquals(VhsLook(wear = 0.9f), rig.player.look)
    }

  @Test
  fun fastForward_whilePlaying_scramblesThePictureWhileTheSearchSettles() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      rig.deck.fastForward()
      runCurrent()
      assertTrue(rig.deck.state.value.settling)

      advanceTimeBy(Timings.searchSettle - 1.milliseconds)
      assertTrue(rig.deck.state.value.settling)

      settle(1.milliseconds)
      assertFalse(rig.deck.state.value.settling)
      assertEquals(Transport.Cue, rig.transport)
    }

  @Test
  fun releaseSearch_inCue_scramblesThePictureWhilePlaySettles() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.fastForward()
      settle()

      rig.deck.releaseSearch()
      runCurrent()
      assertEquals(Transport.Playing, rig.transport)
      assertTrue(rig.deck.state.value.settling)

      settle(Timings.searchSettle)
      assertFalse(rig.deck.state.value.settling)
    }

  @Test
  fun holdSearch_inReview_runsFasterBackwardsUntilLetGo() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.rewind()
      settle()

      rig.deck.holdSearch(true)
      settle()
      assertEquals(-Timings.heldSearchRate, rig.player.state.value.shuttleRate)

      rig.deck.holdSearch(false)
      settle()
      assertEquals(-Timings.searchRate, rig.player.state.value.shuttleRate)
      assertEquals(Transport.Review, rig.transport)
    }

  @Test
  fun holdSearch_sentWithTheButtonThatStartsTheSearch_isKeptUntilTheSearchHasSettled() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      rig.deck.fastForward()
      rig.deck.holdSearch(true)
      runCurrent()
      assertEquals(Timings.searchRate, rig.player.state.value.shuttleRate)

      settle(Timings.searchSettle)
      assertEquals(Transport.Cue, rig.transport)
      assertEquals(Timings.heldSearchRate, rig.player.state.value.shuttleRate)
    }

  @Test
  fun holdSearch_arrivingWhileTheSearchSettles_isCarriedOutAfterIt() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.rewind()
      runCurrent()

      advanceTimeBy(Timings.searchSettle / 2)
      rig.deck.holdSearch(true)
      settle(Timings.searchSettle)

      assertEquals(-Timings.heldSearchRate, rig.player.state.value.shuttleRate)
    }

  @Test
  fun holdSearch_sentBehindAButtonWhileTheDeckIsBusy_followsThatButton() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.fastForward()
      runCurrent()

      rig.deck.rewind()
      rig.deck.holdSearch(true)
      settle(Timings.searchSettle * 2)

      assertEquals(Transport.Review, rig.transport)
      assertEquals(-Timings.heldSearchRate, rig.player.state.value.shuttleRate)
    }

  @Test
  fun holdSearch_sentBeforeTheLastButton_isDroppedWithTheButtonItFollowed() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.fastForward()
      runCurrent()

      rig.deck.holdSearch(true)
      rig.deck.rewind()
      settle(Timings.searchSettle * 2)

      assertEquals(Transport.Review, rig.transport)
      assertEquals(-Timings.searchRate, rig.player.state.value.shuttleRate)
    }

  @Test
  fun releaseSearch_sentWithTheButtonAndItsHold_endsTheSearchOnceItHasBegun() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      rig.deck.fastForward()
      rig.deck.holdSearch(true)
      rig.deck.releaseSearch()
      settle(Timings.searchSettle * 2)

      assertEquals(Transport.Playing, rig.transport)
      assertEquals(null, rig.deck.state.value.searchRate)
    }

  @Test
  fun releaseSearch_inCue_returnsToPlay() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.deck.fastForward()
      settle()

      rig.deck.releaseSearch()
      settle()

      assertEquals(Transport.Playing, rig.transport)
      assertNull(rig.deck.state.value.searchRate)
      assertTrue(rig.player.state.value.playing)
    }

  @Test
  fun reviewReachesTheStart_stopsAtZero() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))
      rig.player.moveTo(1.minutes)
      rig.deck.rewind()
      settle()

      rig.player.emit(TapePlayerEvent.ShuttleReachedEdge(TapeEdge.Start, Duration.ZERO))
      settle()

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(Duration.ZERO, rig.deck.state.value.counter)
      assertContains(rig.events, DeckEvent.TapeStart)
    }

  @Test
  fun tapeEnd_autoRewindOn_rewindsToTheStart() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true, autoRewind = true))

      rig.player.emit(TapePlayerEvent.Ended(TapeLength))
      settle(Timings.stop + 1.seconds)
      assertEquals(Transport.Rewind, rig.transport)
      settle(Timings.fullWind + Timings.stop)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(Duration.ZERO, rig.deck.state.value.counter)
      assertEquals(Duration.ZERO, rig.player.seeks.last())
      assertContains(rig.events, DeckEvent.TapeEnd)
      assertContains(rig.events, DeckEvent.TapeStart)
    }

  @Test
  fun tapeEnd_autoRewindOff_staysStoppedAtTheEnd() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true, autoRewind = false))

      rig.player.emit(TapePlayerEvent.Ended(TapeLength))
      settle(1.minutes)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(TapeLength, rig.deck.state.value.counter)
    }

  @Test
  fun fastForward_fromStopped_windsTheWholeTapeInTheFullWindTime() =
    runTest {
      val rig = loaded()

      rig.deck.fastForward()
      runCurrent()
      assertEquals(Transport.FastForward, rig.transport)
      settle(Timings.fullWind / 2)
      val halfway = rig.deck.state.value.counter
      assertTrue(halfway > TapeLength * 0.4 && halfway < TapeLength * 0.6, "halfway was $halfway")
      assertTrue(rig.player.seeks.isEmpty(), "the player is not moved while winding")
      settle(Timings.fullWind)

      assertEquals(Transport.Stopped, rig.transport)
      assertEquals(TapeLength, rig.deck.state.value.counter)
      assertEquals(listOf(TapeLength), rig.player.seeks)
      assertContains(rig.events, DeckEvent.TapeEnd)
    }

  @Test
  fun stop_whileWinding_stopsWhereTheTapeIs() =
    runTest {
      val rig = loaded()
      rig.deck.fastForward()
      settle(Timings.fullWind / 2)

      rig.deck.stop()
      settle()

      val counter = rig.deck.state.value.counter
      assertEquals(Transport.Stopped, rig.transport)
      assertTrue(counter > Duration.ZERO && counter < TapeLength, "counter was $counter")
      assertEquals(listOf(counter), rig.player.seeks)
    }

  @Test
  fun play_atTheEndOfTheTape_doesNothing() =
    runTest {
      val rig = loaded()
      rig.deck.fastForward()
      settle(Timings.fullWind * 2)

      rig.deck.play()
      settle()

      assertEquals(Transport.Stopped, rig.transport)
    }

  @Test
  fun buttonsDuringATransition_lastOneWins() =
    runTest {
      val rig = loaded()
      rig.deck.play()
      runCurrent()

      rig.deck.pause()
      rig.deck.stop()
      assertEquals(DeckButton.Stop, rig.deck.state.value.pending)
      settle(100.milliseconds)
      assertEquals(Transport.Playing, rig.transport)
      settle()

      assertEquals(Transport.Stopped, rig.transport)
      assertNull(rig.deck.state.value.pending)
      assertFalse(DeckEvent.Paused in rig.events)
    }

  @Test
  fun eject_whilePlaying_stopsThenEjects() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      val ejecting = async { rig.deck.eject() }
      settle(Timings.stop + 100.milliseconds)
      assertEquals(Transport.Ejecting, rig.transport)
      settle(Timings.eject)
      ejecting.await()

      assertEquals(Transport.Empty, rig.transport)
      assertNull(rig.player.video)
      assertEquals(listOf(DeckEvent.Stopped, DeckEvent.Ejected), rig.events.takeLast(2))
    }

  @Test
  fun eject_pressedBeforeAnotherButton_isStillCarriedOut() =
    runTest {
      val rig = loaded()
      rig.deck.play()
      runCurrent()

      val ejecting = async { rig.deck.eject() }
      runCurrent()
      rig.deck.pause()
      settle(1.minutes)
      ejecting.await()

      assertEquals(Transport.Empty, rig.transport)
    }

  @Test
  fun playbackFails_whilePlaying_stopsAndReports() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      rig.player.emit(TapePlayerEvent.Failed(MediaError.Unreadable))
      settle()

      assertEquals(Transport.Stopped, rig.transport)
      assertContains(rig.events, DeckEvent.Failed(MediaError.Unreadable))
    }

  @Test
  fun counter_whilePlaying_followsThePlayer() =
    runTest {
      val rig = loaded(DeckSettings(autoPlay = true))

      rig.player.moveTo(42.seconds)
      runCurrent()

      assertEquals(42.seconds, rig.deck.state.value.counter)
      assertEquals(0.07f, rig.deck.state.value.played, absoluteTolerance = 0.001f)
    }
}
