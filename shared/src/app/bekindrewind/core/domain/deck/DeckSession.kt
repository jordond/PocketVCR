package app.bekindrewind.core.domain.deck

import app.bekindrewind.core.platform.media.TapePlayer
import kotlinx.coroutines.CoroutineScope

/** A deck with the player whose picture it shows. Whoever opened it closes it. */
class DeckSession(
  val deck: Deck,
  val picture: TapePlayer,
) : AutoCloseable {
  override fun close() = picture.close()
}

fun interface DeckSessionFactory {
  /** A new deck whose transport runs in [scope]. */
  fun open(scope: CoroutineScope): DeckSession
}
