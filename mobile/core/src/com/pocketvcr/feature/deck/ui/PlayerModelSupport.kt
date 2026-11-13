package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.ui.components.TransportButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val TransportButton.search: Transport?
  get() =
    when (this) {
      TransportButton.FastForward -> Transport.Cue
      TransportButton.Rewind -> Transport.Review
      TransportButton.PlayPause -> null
    }

internal val VideoInfo.aspectRatio: Float?
  get() = displaySize.takeIf { it.width > 0 && it.height > 0 }?.let { it.width.toFloat() / it.height }

/** A held rewind or fast forward, and whether the hold is what began the search. */
internal class SearchHold(
  val beganSearch: Boolean,
)

/**
 * Saves the tape's look. Saves run one after another in the application scope so that they finish
 * even when the screen has gone, and a look being dragged is saved once it has rested.
 */
internal class LookSaver(
  private val scope: CoroutineScope,
  private val appScope: CoroutineScope,
  private val repository: TapeRepository,
) {
  var tape: TapeId? = null
  private var unsaved: VhsLook? = null
  private var timer: Job? = null
  private var saving: Job? = null

  fun save(
    id: TapeId,
    look: VhsLook,
  ) {
    val before = saving
    saving =
      appScope.launch {
        before?.join()
        repository.setLook(id, look)
      }
  }

  fun change(look: VhsLook) {
    if (tape == null) return
    unsaved = look
    timer?.cancel()
    timer =
      scope.launch {
        delay(PlayerModel.SaveDelay)
        flush()
      }
  }

  fun flush() {
    timer?.cancel()
    val look = unsaved ?: return
    unsaved = null
    tape?.let { save(it, look) }
  }

  suspend fun settle() {
    saving?.join()
  }
}

/** Pauses a deck that is playing or searching, then cuts the sound its pause did not end. */
internal fun Deck.pauseThenQuiet(feedback: DeckFeedback) {
  val transport = state.value.transport
  if (transport == Transport.Playing || transport.searching) pause()
  feedback.quiet()
}
