package com.pocketvcr.core.domain.deck.transport

import com.pocketvcr.core.model.deck.DeckState
import com.pocketvcr.core.model.deck.ServoSettle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * Re-locks the servo after play starts or picture search changes. A settle that does not hold the deck is timed by
 * the run loop, which asks when the next one is due.
 */
internal class DeckSettle(
  private val state: MutableStateFlow<DeckState>,
  private val timeSource: TimeSource.WithComparableMarks,
) {
  private var until: ComparableTimeMark? = null

  fun untilDue(): Duration? = until?.let { (-it.elapsedNow()).coerceAtLeast(Duration.ZERO) }

  fun begin(
    kind: ServoSettle,
    length: Duration,
  ) {
    until = timeSource.markNow() + length
    state.update { it.copy(settle = kind, settleLength = length) }
  }

  fun endIfDue() {
    if (until?.let { it.elapsedNow() >= Duration.ZERO } == true) end()
  }

  suspend fun hold(
    kind: ServoSettle,
    length: Duration,
  ) {
    until = null
    state.update { it.copy(settle = kind, settleLength = length) }
    try {
      delay(length)
    } finally {
      end()
    }
  }

  fun end() {
    until = null
    state.update { it.copy(settle = null, settleLength = Duration.ZERO) }
  }

  fun forget() {
    until = null
  }
}
