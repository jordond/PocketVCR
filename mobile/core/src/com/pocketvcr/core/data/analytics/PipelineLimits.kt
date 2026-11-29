package com.pocketvcr.core.data.analytics

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Drops events at every limit rather than waiting.
 */
internal object PipelineLimits {
  /**
   * Caps the events recorded and not yet taken by the consumer. Full, the oldest goes.
   */
  const val Channel = 256

  /**
   * Caps the events held in memory before the notice has been shown. Full, the oldest goes.
   */
  const val BeforeNotice = 100

  /**
   * Counts the events that wait in memory, while the app is in front, before they are written.
   */
  const val WriteAt = 20

  /**
   * Caps one segment, and so one request.
   */
  const val Batch = 50

  /**
   * Caps the events on disk. Past it, the oldest segments go.
   */
  const val QueuedEvents = 500

  const val QueuedBytes = 256L * 1024

  /**
   * Keeps a segment under the server's refusal of an event older than 8 days.
   */
  val QueuedFor = 7.days

  /**
   * Waits this long after the app comes to the front before a send, so it never competes with the launch.
   */
  val AfterArriving = 5.seconds

  /**
   * Sends with [WriteAt] waiting only when the last send was longer ago than this.
   */
  val BetweenSends = 1.minutes

  val SessionGap = 30.minutes

  /**
   * Holds the waits after the first, second, third and every later failure in a row.
   */
  val Backoff = listOf(30.seconds, 2.minutes, 10.minutes, 1.hours)

  /**
   * Makes a backoff this much shorter or longer at random, so installs do not retry in step.
   */
  const val Jitter = 0.2
}
