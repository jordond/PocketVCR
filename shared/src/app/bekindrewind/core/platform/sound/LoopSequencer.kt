package app.bekindrewind.core.platform.sound

import kotlin.concurrent.Volatile

internal class LoopSequencer(
  private val start: ShortArray,
  private val body: ShortArray,
  private val end: ShortArray,
) {
  private enum class Phase { Start, Body, Done }

  @Volatile private var stopRequested = false
  private var phase = Phase.Start

  val ending: Boolean get() = stopRequested

  fun requestStop() {
    stopRequested = true
  }

  /** The next clip to play, or null once the end clip has been handed out. */
  fun next(): ShortArray? =
    when (phase) {
      Phase.Start -> {
        phase = Phase.Body
        start
      }
      Phase.Body -> {
        if (stopRequested) {
          phase = Phase.Done
          end
        } else {
          body
        }
      }
      Phase.Done -> {
        null
      }
    }
}
