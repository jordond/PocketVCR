package com.pocketvcr.core.domain.deck.transport

import kotlin.time.ComparableTimeMark
import kotlin.time.Duration

/**
 * Speeds up, runs and slows down before it stops. [index] is the video, counting from 0, whose mark an index wind winds
 * to, and null for a wind to an end of the tape.
 */
internal class WindTravel(
  val from: Duration,
  val to: Duration,
  private val travel: Duration,
  private val started: ComparableTimeMark,
  val index: Int? = null,
) {
  val finished: Boolean
    get() = started.elapsedNow() >= travel

  fun position(): Duration {
    val progress = (started.elapsedNow() / travel).coerceIn(0.0, 1.0)
    val eased = progress * progress * (3 - 2 * progress)
    return from + (to - from) * eased
  }
}
