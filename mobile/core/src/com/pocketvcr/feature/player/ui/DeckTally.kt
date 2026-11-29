package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.DurationBucket
import com.pocketvcr.core.model.deck.Transport
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * One event a sitting, never one a key press. It follows the deck's transport, so a key that did nothing counts for
 * nothing.
 */
internal class DeckTally(
  private val timeSource: TimeSource.WithComparableMarks,
) {
  private var transport = Transport.Empty
  private var playingSince: ComparableTimeMark? = null
  private var watched = Duration.ZERO
  private var played = false
  private var reachedEnd = false
  private var rewinds = 0
  private var fastForwards = 0
  private var searches = 0
  private var pauses = 0
  private var fullscreen = false
  private var remote = false

  fun onTransport(next: Transport) {
    if (next == transport) return
    if (transport == Transport.Playing) stopWatch()
    when (next) {
      Transport.Playing -> {
        played = true
        playingSince = timeSource.markNow()
      }
      Transport.Paused -> {
        pauses += 1
      }
      Transport.Rewind -> {
        rewinds += 1
      }
      Transport.FastForward -> {
        fastForwards += 1
      }
      Transport.Cue, Transport.Review -> {
        searches += 1
      }
      else -> {
      }
    }
    transport = next
  }

  /**
   * Counts as watched to the end only when the tape ran out forwards.
   */
  fun onTapeEnd() {
    if (transport == Transport.Playing || transport == Transport.Cue ||
      transport == Transport.FastForward
    ) {
      reachedEnd = true
    }
  }

  fun fullscreenUsed() {
    fullscreen = true
  }

  fun remoteOpened() {
    remote = true
  }

  /**
   * Gives null when the tape never played: the play is the denominator.
   */
  fun finish(): AnalyticsEvent.DeckSession? {
    if (transport == Transport.Playing) stopWatch()
    transport = Transport.Empty
    if (!played) return null
    played = false
    return AnalyticsEvent.DeckSession(
      watched = DurationBucket.of(watched),
      reachedEnd = reachedEnd,
      rewinds = rewinds,
      fastForwards = fastForwards,
      pictureSearches = searches,
      pauses = pauses,
      fullscreenUsed = fullscreen,
      remoteOpened = remote,
    )
  }

  private fun stopWatch() {
    playingSince?.let { watched += it.elapsedNow() }
    playingSince = null
  }
}
