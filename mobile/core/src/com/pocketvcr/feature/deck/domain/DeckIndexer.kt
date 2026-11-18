package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckState
import com.pocketvcr.core.domain.deck.DeckTimings
import com.pocketvcr.core.domain.deck.Transport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Duration

/**
 * The index marks that the tape's player can reach. The deck is handed every part that plays, but a
 * player that plays fewer of them has a shorter tape, and a mark past its end is not on it. An unknown duration leaves the marks as they are.
 */
internal fun List<Duration>.within(duration: Duration): List<Duration> =
  if (duration <= Duration.ZERO) this else filterIndexed { i, mark -> i == 0 || mark < duration }

/** The index keys and the list's request for a video: where they wind to, and what follows. */
internal class DeckIndexer(
  private val winder: DeckWinder,
  private val state: MutableStateFlow<DeckState>,
  private val timings: DeckTimings,
  private val release: () -> Unit,
) {
  /**
   * Winds to a mark. A stopped deck stays stopped there. From play, pause, cue and review the tape is
   * released first and play follows. A wind that is running is retargeted from where it is, and keeps
   * a play that was waiting on it, whether it is an index wind or not.
   */
  fun request(
    request: IndexRequest,
    transport: Transport,
  ) {
    val target = target(request, state.value) ?: return
    when (transport) {
      Transport.Stopped -> {
        winder.startIndex(target, AfterWind.Rest)
      }
      Transport.FastForward, Transport.Rewind -> {
        winder.startIndex(target, if (winder.after == AfterWind.Play) AfterWind.Play else AfterWind.Rest)
      }
      Transport.Playing, Transport.Paused, Transport.Cue, Transport.Review -> {
        release()
        winder.startIndex(target, AfterWind.Play)
      }
      Transport.Empty, Transport.Loading, Transport.Ejecting -> {
        Unit
      }
    }
  }

  /** The video to wind to, or null when the key does nothing. */
  private fun target(
    request: IndexRequest,
    current: DeckState,
  ): Int? {
    val last = current.marks.size - 1
    val here = winder.indexTarget ?: current.part
    return when (request) {
      is IndexRequest.To -> {
        request.part.takeIf { it in 0..last }
      }
      IndexRequest.Forward -> {
        if (here < last) here + 1 else null
      }
      IndexRequest.Back -> {
        when {
          here <= 0 -> null
          winder.indexing -> here - 1
          current.counter - current.marks[here] < timings.indexBackWindow -> here - 1
          else -> here
        }
      }
    }
  }
}
