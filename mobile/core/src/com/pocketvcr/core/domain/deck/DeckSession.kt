package com.pocketvcr.core.domain.deck

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.CoroutineScope

/**
 * Whoever opened it closes it.
 */
internal class DeckSession(
  val deck: Deck,
  val picture: TapePlayer,
) : AutoCloseable {
  /**
   * Asks the deck to stand by and lets go of the videos the picture reads, while nothing shows the picture. The tape
   * stays in the deck where it was.
   */
  fun putAway() {
    deck.standBy()
    picture.release()
  }

  /**
   * Reads the videos again after [putAway], where the tape was. Call it even when they were not let go of yet, since a
   * load under way would let go of them once it is done.
   */
  suspend fun takeOut(): MediaError? = picture.restore()

  override fun close() = picture.close()
}

internal fun interface DeckSessionFactory {
  fun open(scope: CoroutineScope): DeckSession
}
