package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckPhase
import com.pocketvcr.core.domain.deck.DeckSettings
import com.pocketvcr.core.domain.deck.DeckTimings
import com.pocketvcr.core.domain.deck.MechanismStep
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.MediaError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val Video = VideoRef.File("tape.mp4")
private val OneVideo = listOf(PartToPlay.original(wholeVideo(PartId("p"), Video, 10.minutes)))
private val Frame = PictureRatio(16, 9)
private val Timings = DeckTimings()
private val Seating = DeckPhase(MechanismStep.Seating, Timings.loadSeat)
private val Threading = DeckPhase(MechanismStep.Threading, Timings.loadThread)
private val Unthreading = DeckPhase(MechanismStep.Unthreading, Timings.ejectUnthread)
private val Unseating = DeckPhase(MechanismStep.Unseating, Timings.ejectUnseat)
private val EjectTotal = DeckTimings().run { ejectUnthread + ejectUnseat }

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultDeckPhasesTest {
  private class Rig(
    private val scope: TestScope,
    autoPlay: Boolean = false,
    player: FakeTapePlayer = FakeTapePlayer(duration = 10.minutes),
  ) {
    val deck =
      DefaultDeck(
        player,
        scope.backgroundScope,
        scope.testScheduler.timeSource,
        Timings,
      ) { DeckSettings(autoPlay = autoPlay) }
    val events = mutableListOf<DeckEvent>()
    val stamps = mutableMapOf<DeckEvent, Duration>()

    init {
      scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) {
        deck.events.collect {
          events += it
          stamps.getOrPut(it) { scope.currentTime.milliseconds }
        }
      }
    }

    val phase: DeckPhase?
      get() = deck.state.value.phase

    fun advance(time: Duration) {
      scope.advanceTimeBy(time)
      scope.runCurrent()
    }
  }

  private suspend fun TestScope.loaded(autoPlay: Boolean = false): Rig {
    val rig = Rig(this, autoPlay)
    val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
    advanceTimeBy(8.seconds)
    assertNull(inserting.await())
    return rig
  }

  @Test
  fun insert_whileLoading_phasesFollowInOrderWithTheirLengths() =
    runTest {
      val rig = Rig(this)
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      runCurrent()
      assertEquals(Seating, rig.phase)

      rig.advance(Timings.loadSeat - 1.milliseconds)
      assertEquals(Seating, rig.phase)
      rig.advance(1.milliseconds)
      assertEquals(Threading, rig.phase)
      rig.advance(Timings.loadThread)

      assertNull(inserting.await())
      assertNull(rig.phase)
    }

  @Test
  fun insert_emptyDeck_landsThenIsSeatedThenThreadedAtTheDecksTimings() =
    runTest {
      val rig = Rig(this)
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      rig.advance(5.seconds)
      inserting.await()

      assertEquals(0.milliseconds, rig.stamps[DeckEvent.Inserted])
      assertEquals(Timings.loadLand, rig.stamps[DeckEvent.Landed])
      assertEquals(Timings.loadSeat, rig.stamps[DeckEvent.Seated])
      assertEquals(Timings.loadSeat + Timings.loadThread, rig.stamps[DeckEvent.Threaded])
    }

  @Test
  fun insert_loadTakingOneHundredMilliseconds_keepsTheFixedLengths() =
    runTest {
      val player = FakeTapePlayer(duration = 10.minutes).apply { loadTime = 100.milliseconds }
      val rig = Rig(this, player = player)
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      rig.advance(5.seconds)
      inserting.await()

      assertEquals(Timings.loadSeat, rig.stamps[DeckEvent.Seated])
      assertEquals(Timings.loadSeat + Timings.loadThread, rig.stamps[DeckEvent.Threaded])
    }

  @Test
  fun insert_loadFailingBeforeTheTapeIsSeated_neverSeatsOrThreads() =
    runTest {
      val player =
        FakeTapePlayer(duration = 10.minutes).apply {
          loadTime = 500.milliseconds
          loadError = MediaError.Busy
        }
      val rig = Rig(this, player = player)
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      rig.advance(5.seconds)

      assertEquals(MediaError.Busy, inserting.await())
      assertEquals(listOf(DeckEvent.Inserted, DeckEvent.Landed, DeckEvent.Failed(MediaError.Busy)), rig.events)
      assertNull(rig.phase)
      assertEquals(Transport.Empty, rig.deck.state.value.transport)
    }

  @Test
  fun insert_loadFailingWhileThreading_failsAfterTheTapeWasSeated() =
    runTest {
      val player =
        FakeTapePlayer(duration = 10.minutes).apply {
          loadTime = Timings.loadSeat + 500.milliseconds
          loadError = MediaError.Busy
        }
      val rig = Rig(this, player = player)
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      rig.advance(5.seconds)

      assertEquals(MediaError.Busy, inserting.await())
      assertEquals(
        listOf(DeckEvent.Inserted, DeckEvent.Landed, DeckEvent.Seated, DeckEvent.Failed(MediaError.Busy)),
        rig.events,
      )
      assertNull(rig.phase)
      assertEquals(Transport.Empty, rig.deck.state.value.transport)
    }

  @Test
  fun insert_loadSlowerThanSeating_threadingStillRunsItsFullLength() =
    runTest {
      val player = FakeTapePlayer(duration = 10.minutes).apply { loadTime = Timings.loadSeat + 700.milliseconds }
      val rig = Rig(this, player = player)
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      runCurrent()

      rig.advance(Timings.loadSeat)
      assertEquals(Threading, rig.phase)
      rig.advance(Timings.loadThread - 1.milliseconds)
      assertEquals(Threading, rig.phase)
      rig.advance(1.milliseconds)

      assertNull(inserting.await())
      assertNull(rig.phase)
      assertEquals(Timings.loadSeat, rig.stamps[DeckEvent.Seated])
    }

  @Test
  fun insert_loadSlowerThanBothPhases_threadingWaitsForTheLoad() =
    runTest {
      val player = FakeTapePlayer(duration = 10.minutes).apply { loadTime = 6.seconds }
      val rig = Rig(this, player = player)
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      runCurrent()

      rig.advance(5.seconds)
      assertEquals(Threading, rig.phase)
      rig.advance(1.seconds)

      assertNull(inserting.await())
      assertNull(rig.phase)
    }

  @Test
  fun eject_loadedDeck_phasesFollowInOrderWithTheirLengths() =
    runTest {
      val rig = loaded()
      val ejecting = async { rig.deck.eject() }
      runCurrent()
      assertEquals(Unthreading, rig.phase)

      rig.advance(Timings.ejectUnthread - 1.milliseconds)
      assertEquals(Unthreading, rig.phase)
      rig.advance(1.milliseconds)
      assertEquals(Unseating, rig.phase)
      rig.advance(Timings.ejectUnseat)

      ejecting.await()
      assertNull(rig.phase)
    }

  @Test
  fun eject_loadedDeck_startsAtOnceAndEndsAfterItsTwoPhases() =
    runTest {
      val rig = loaded()
      val began = currentTime.milliseconds
      val ejecting = async { rig.deck.eject() }
      rig.advance(5.seconds)
      ejecting.await()

      assertEquals(began, rig.stamps[DeckEvent.EjectStarted])
      assertEquals(began + EjectTotal, rig.stamps[DeckEvent.Ejected])
    }

  @Test
  fun eject_whilePlaying_takesItsTwoPhasesAndNotMore() =
    runTest {
      val rig = loaded(autoPlay = true)
      val began = currentTime.milliseconds
      val ejecting = async { rig.deck.eject() }
      rig.advance(EjectTotal - 1.milliseconds)
      assertEquals(Transport.Ejecting, rig.deck.state.value.transport)
      rig.advance(1.milliseconds)

      ejecting.await()
      assertEquals(began + EjectTotal, rig.stamps[DeckEvent.Ejected])
    }

  @Test
  fun eject_whileWinding_rewindsFirstThenTakesItsTwoPhases() =
    runTest {
      val rig = loaded()
      rig.deck.fastForward()
      rig.advance(Timings.fullWind / 2)
      val counter = rig.deck.state.value.counter
      val began = currentTime.milliseconds
      val ejecting = async { rig.deck.eject() }
      rig.advance(Timings.ejectRewind + EjectTotal - 1.milliseconds)

      assertEquals(Transport.Ejecting, rig.deck.state.value.transport)
      assertEquals(true, counter > Duration.ZERO)
      assertEquals(Duration.ZERO, rig.deck.state.value.counter)
      rig.advance(1.milliseconds)
      ejecting.await()
      assertEquals(began + Timings.ejectRewind + EjectTotal, rig.stamps[DeckEvent.Ejected])
    }

  @Test
  fun phase_outsideLoadingAndEjecting_isNull() =
    runTest {
      val rig = Rig(this)
      assertNull(rig.phase)
      val inserting = async { rig.deck.insert(OneVideo, Frame, VhsLook()) }
      rig.advance(5.seconds)
      inserting.await()
      assertNull(rig.phase)

      rig.deck.play()
      rig.advance(5.seconds)
      assertEquals(Transport.Playing, rig.deck.state.value.transport)
      assertNull(rig.phase)

      rig.deck.pause()
      rig.advance(1.seconds)
      assertNull(rig.phase)
    }
}
