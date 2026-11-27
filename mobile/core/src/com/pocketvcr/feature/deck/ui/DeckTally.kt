package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.DurationBucket
import com.pocketvcr.core.domain.deck.Transport
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * One sitting at the deck, as it is counted when the tape comes out: how long it played, as
 * a bucket, whether it ran to its end, and how often it was wound, searched and paused. One event a
 * sitting, never one a key press. It follows the deck's transport, so a key that did nothing counts
 * for nothing.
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

  /** Whether the tape has played at all in this sitting. */
  val hasPlayed: Boolean get() = played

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
        // The other modes are not counted.
      }
    }
    transport = next
  }

  /** The tape ran out. It counts as watched to the end only when it ran out forwards. */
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

  /** The sitting as it is counted, or null when the tape never played: the play is the denominator. */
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

/** Which of the picture's controls moved while the remote or the picture controls were out. Never to what. */
internal class LookTally {
  var tracking = false
  var wear = false
  var speed = false
  var shape = false
  var glass = false
  var format = false
  var reset = false

  /** What moved, or null when nothing did. It starts again from nothing. */
  fun finish(): AnalyticsEvent.LookSaved? {
    if (!(tracking || wear || speed || shape || glass || format || reset)) return null
    val event = AnalyticsEvent.LookSaved(tracking, wear, speed, shape, glass, format, reset)
    tracking = false
    wear = false
    speed = false
    shape = false
    glass = false
    format = false
    reset = false
    return event
  }
}
