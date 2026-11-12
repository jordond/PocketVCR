package app.bekindrewind.core.platform.sound

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

private val DefaultLead = 150.milliseconds

/**
 * The iOS output schedules every chunk it is given at once, so an open-ended stream has to hold itself back
 * or it would run away. Keeps about [lead] of audio queued ahead of real time.
 */
internal class LoopPacer(
  private val timeSource: TimeSource.WithComparableMarks,
  private val lead: Duration = DefaultLead,
) {
  fun pace(
    sampleRate: SampleRate,
    next: () -> ShortArray?,
  ): Flow<ShortArray> =
    flow {
      val started = timeSource.markNow()
      var queued = Duration.ZERO
      while (true) {
        val chunk = next() ?: break
        emit(chunk)
        queued += sampleRate.durationOf(chunk.size)
        val ahead = queued - started.elapsedNow()
        if (ahead > lead) delay(ahead - lead)
      }
    }
}
