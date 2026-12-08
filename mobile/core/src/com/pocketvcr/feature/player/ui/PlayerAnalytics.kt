package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.CountBucket
import com.pocketvcr.core.model.analytics.counted
import com.pocketvcr.core.model.analytics.token
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.settings.DeckStyle
import dev.zacsweers.metro.Inject
import kotlin.time.TimeSource

/**
 * Holds the sitting ([DeckTally]) and the controls that moved ([LookTally]) until they are counted, so it is one per
 * Model: it is not scoped, and each Model is given its own.
 */
@Inject
internal class PlayerAnalytics(
  private val analytics: Analytics,
  timeSource: TimeSource.WithComparableMarks,
) {
  private val sitting = DeckTally(timeSource)
  private val moved = LookTally()

  fun onTransport(transport: Transport) = sitting.onTransport(transport)

  fun onTapeEnd() = sitting.onTapeEnd()

  fun fullscreenUsed() = sitting.fullscreenUsed()

  fun remoteOpened() = sitting.remoteOpened()

  fun playbackFailed(error: MediaError) = analytics.track(AnalyticsEvent.PlaybackFailed(error.counted))

  fun tapePlayed(
    first: Boolean,
    videos: Int,
  ) = analytics.track(AnalyticsEvent.TapePlayed(first = first, videos = CountBucket.of(videos)))

  fun trackingMoved() {
    moved.tracking = true
  }

  fun wearMoved() {
    moved.wear = true
  }

  fun speedMoved() {
    moved.speed = true
  }

  fun shapeMoved() {
    moved.shape = true
  }

  fun glassMoved() {
    moved.glass = true
  }

  fun hissMoved() {
    moved.hiss = true
  }

  fun formatMoved() {
    moved.format = true
  }

  fun deckChanged(
    deck: DeckStyle,
    owned: Boolean,
  ) = analytics.track(AnalyticsEvent.DeckStyleChanged(token(deck.name), owned))

  fun lookReset() {
    moved.reset = true
  }

  fun controlsPutAway() {
    moved.finish()?.let(analytics::track)
  }

  /**
   * Counts the controls that moved and are not counted yet, then the sitting itself, which is not counted when the tape
   * never played. Call it however the player was left.
   */
  fun sittingEnded() {
    controlsPutAway()
    sitting.finish()?.let(analytics::track)
  }
}
