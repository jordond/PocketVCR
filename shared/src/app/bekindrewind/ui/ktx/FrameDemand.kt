package app.bekindrewind.ui.ktx

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlin.time.Duration

/** The time of the next frame, in milliseconds. It is the platform's frame clock, or a fake in a test. */
internal fun interface FrameSource {
  suspend fun nextFrameMillis(): Long
}

/**
 * Advances time by frame deltas, and only while something needs it: a loop in composition, or a
 * sequence that has not reached its end. Loops do not count when [loopsHeld]. Because only deltas
 * are added, time does not jump over an idle stretch.
 */
@Stable
internal class FrameDemand(
  private val loopsHeld: Boolean,
  private val frames: FrameSource,
) {
  var nowMillis: Long by mutableLongStateOf(0L)
    private set

  private val elapsed = MutableStateFlow(0L)
  private val loops = MutableStateFlow(0)
  private val sequences = MutableStateFlow(0)

  suspend fun loop() {
    if (loopsHeld) return
    loops.update { it + 1 }
    try {
      awaitCancellation()
    } finally {
      loops.update { it - 1 }
    }
  }

  suspend fun sequence(
    startMillis: Long,
    length: Duration,
  ) {
    sequences.update { it + 1 }
    try {
      elapsed.first { it - startMillis >= length.inWholeMilliseconds }
    } finally {
      sequences.update { it - 1 }
    }
  }

  suspend fun run() {
    combine(loops, sequences) { loops, sequences -> sequences > 0 || loops > 0 }
      .distinctUntilChanged()
      .collectLatest { needed ->
        if (!needed) return@collectLatest
        var last = frames.nextFrameMillis()
        while (true) {
          val now = frames.nextFrameMillis()
          nowMillis += now - last
          elapsed.value = nowMillis
          last = now
        }
      }
  }
}
