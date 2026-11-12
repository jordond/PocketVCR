package app.bekindrewind.core.platform.sound

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class LoopPacerTest {
  private val oneSecond = ShortArray(1_000)

  @Test
  fun pace_chunksAheadOfTheLead_waitsForTheClock() =
    runTest {
      val pacer = LoopPacer(testScheduler.timeSource)
      val remaining = ArrayDeque(listOf(oneSecond, oneSecond, oneSecond))
      val emittedAt = mutableListOf<Long>()

      pacer.pace(FakeSampleRate) { remaining.removeFirstOrNull() }.onEach { emittedAt += currentTime }.toList()

      assertEquals(listOf(0L, 850L, 1_850L), emittedAt)
    }

  @Test
  fun pace_chunkWithinTheLead_doesNotWait() =
    runTest {
      val pacer = LoopPacer(testScheduler.timeSource)
      val remaining = ArrayDeque(listOf(ShortArray(100), ShortArray(100)))
      val emittedAt = mutableListOf<Long>()

      pacer.pace(FakeSampleRate) { remaining.removeFirstOrNull() }.onEach { emittedAt += currentTime }.toList()

      assertEquals(listOf(0L, 0L), emittedAt)
    }
}
