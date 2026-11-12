package app.bekindrewind.ui.ktx

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private class FakeFrames : FrameSource {
  private val times = Channel<Long>(Channel.UNLIMITED)
  var requests = 0
    private set

  override suspend fun nextFrameMillis(): Long {
    requests++
    return times.receive()
  }

  fun frame(millis: Long) {
    times.trySend(millis)
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FrameDemandTest {
  private val frames = FakeFrames()

  private fun TestScope.demand(loopsHeld: Boolean = false): FrameDemand =
    FrameDemand(loopsHeld, frames).also {
      backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { it.run() }
    }

  private fun TestScope.keep(block: suspend () -> Unit): Job =
    backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
      block()
    }

  @Test
  fun run_nothingAnimating_asksForNoFrames() =
    runTest {
      val demand = demand()
      runCurrent()

      assertEquals(0, frames.requests)
      assertEquals(0L, demand.nowMillis)
    }

  @Test
  fun loop_registered_advancesByFrameDeltas() =
    runTest {
      val demand = demand()
      keep { demand.loop() }
      runCurrent()
      frames.frame(1000)
      frames.frame(1016)
      frames.frame(1032)
      runCurrent()

      assertEquals(32L, demand.nowMillis)
    }

  @Test
  fun loop_leftComposition_stopsAskingForFrames() =
    runTest {
      val demand = demand()
      val loop = keep { demand.loop() }
      runCurrent()
      frames.frame(10)
      frames.frame(20)
      runCurrent()
      loop.cancel()
      runCurrent()
      val requested = frames.requests
      frames.frame(30)
      runCurrent()

      assertEquals(requested, frames.requests)
      assertEquals(10L, demand.nowMillis)
    }

  @Test
  fun loop_afterAnIdleStretch_doesNotJumpTime() =
    runTest {
      val demand = demand()
      val first = keep { demand.loop() }
      runCurrent()
      frames.frame(0)
      frames.frame(100)
      runCurrent()
      first.cancel()
      runCurrent()
      keep { demand.loop() }
      runCurrent()
      frames.frame(50_000)
      frames.frame(50_016)
      runCurrent()

      assertEquals(116L, demand.nowMillis)
    }

  @Test
  fun sequence_runs_reachesItsEndThenReleasesTheFrames() =
    runTest {
      val demand = demand()
      var done = false
      keep {
        demand.sequence(0L, 150.milliseconds)
        done = true
      }
      runCurrent()
      frames.frame(0)
      frames.frame(100)
      runCurrent()
      assertFalse(done)
      frames.frame(200)
      runCurrent()
      val requested = frames.requests
      frames.frame(300)
      runCurrent()

      assertTrue(done)
      assertEquals(200L, demand.nowMillis)
      assertEquals(requested, frames.requests)
    }

  @Test
  fun sequence_whenHeld_stillRunsToItsEnd() =
    runTest {
      val demand = demand(loopsHeld = true)
      var done = false
      keep {
        demand.sequence(0L, 100.milliseconds)
        done = true
      }
      runCurrent()
      frames.frame(5)
      frames.frame(60)
      frames.frame(130)
      runCurrent()

      assertTrue(done)
      assertEquals(1f, FrozenMotionClock(demand.nowMillis).progressSince(0L, 100.milliseconds))
    }

  @Test
  fun loop_whenHeld_asksForNoFrames() =
    runTest {
      val demand = demand(loopsHeld = true)
      keep { demand.loop() }
      runCurrent()

      assertEquals(0, frames.requests)
      assertEquals(0L, demand.nowMillis)
    }
}
