package com.pocketvcr.core.domain.deck

import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.CoroutineScope

/**
 * Whoever opened it closes it.
 */
internal class DeckSession(
  val deck: Deck,
  val picture: TapePlayer,
) : AutoCloseable {
  override fun close() = picture.close()
}

internal fun interface DeckSessionFactory {
  fun open(scope: CoroutineScope): DeckSession
}
