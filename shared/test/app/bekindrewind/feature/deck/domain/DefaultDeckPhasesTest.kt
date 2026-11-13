package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckPhase
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.deck.DeckTimings
import app.bekindrewind.core.domain.deck.MechanismStep
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.FakeTapePlayer
import app.bekindrewind.core.platform.media.MediaError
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
private val Timings = DeckTimings()
private val Seating = DeckPhase(MechanismStep.Seating, 1200.milliseconds)
private val Threading = DeckPhase(MechanismStep.Threading, 1500.milliseconds)
private val Unthreading = DeckPhase(MechanismStep.Unthreading, 750.milliseconds)
private val Unseating = DeckPhase(MechanismStep.Unseating, 600.milliseconds)
private val EjectTotal = 1350.milliseconds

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
    val inserting = async { rig.deck.insert(Video, VhsLook()) }
    advanceTimeBy(5.seconds)
    assertNull(inserting.await())
    return rig
  }

  @Test
  fun insert_whileLoading_phasesFollowInOrderWithTheirLengths() =
    runTest {
      val rig = Rig(this)
      val inserting = async { rig.deck.insert(Video, VhsLook()) }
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
  fun insert_emptyDeck_seatedAt1200AndThreadedAt2700() =
    runTest {
      val rig = Rig(this)
      val inserting = async { rig.deck.insert(Video, VhsLook()) }
      rig.advance(5.seconds)
      inserting.await()

      assertEquals(0.milliseconds, rig.stamps[DeckEvent.Inserted])
      assertEquals(1200.milliseconds, rig.stamps[DeckEvent.Seated])
      assertEquals(2700.milliseconds, rig.stamps[DeckEvent.Threaded])
    }

  @Test
  fun insert_loadTakingOneHundredMilliseconds_keepsTheFixedLengths() =
    runTest {
      val player = FakeTapePlayer(duration = 10.minutes).apply { loadTime = 100.milliseconds }
      val rig = Rig(this, player = player)
      val inserting = async { rig.deck.insert(Video, VhsLook()) }
      rig.advance(5.seconds)
      inserting.await()

      assertEquals(1200.milliseconds, rig.stamps[DeckEvent.Seated])
      assertEquals(2700.milliseconds, rig.stamps[DeckEvent.Threaded])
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
      val inserting = async { rig.deck.insert(Video, VhsLook()) }
      rig.advance(5.seconds)

      assertEquals(MediaError.Busy, inserting.await())
      assertEquals(listOf(DeckEvent.Inserted, DeckEvent.Failed(MediaError.Busy)), rig.events)
      assertNull(rig.phase)
      assertEquals(Transport.Empty, rig.deck.state.value.transport)
    }

  @Test
  fun insert_loadFailingWhileThreading_failsAfterTheTapeWasSeated() =
    runTest {
      val player =
        FakeTapePlayer(duration = 10.minutes).apply {
          loadTime = 2.seconds
          loadError = MediaError.Busy
        }
      val rig = Rig(this, player = player)
      val inserting = async { rig.deck.insert(Video, VhsLook()) }
      rig.advance(5.seconds)

      assertEquals(MediaError.Busy, inserting.await())
      assertEquals(listOf(DeckEvent.Inserted, DeckEvent.Seated, DeckEvent.Failed(MediaError.Busy)), rig.events)
      assertNull(rig.phase)
      assertEquals(Transport.Empty, rig.deck.state.value.transport)
    }

  @Test
  fun insert_loadSlowerThanSeating_threadingStillRunsItsFullLength() =
    runTest {
      val player = FakeTapePlayer(duration = 10.minutes).apply { loadTime = 1900.milliseconds }
      val rig = Rig(this, player = player)
      val inserting = async { rig.deck.insert(Video, VhsLook()) }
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
      val player = FakeTapePlayer(duration = 10.minutes).apply { loadTime = 4.seconds }
      val rig = Rig(this, player = player)
      val inserting = async { rig.deck.insert(Video, VhsLook()) }
      runCurrent()

      rig.advance(3.seconds)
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
  fun eject_loadedDeck_startsAtOnceAndEndsAt1350() =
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
  fun eject_whilePlaying_takes1350NotMore() =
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
  fun eject_whileWinding_rewindsFirstThenTakes1350() =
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
      val inserting = async { rig.deck.insert(Video, VhsLook()) }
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
