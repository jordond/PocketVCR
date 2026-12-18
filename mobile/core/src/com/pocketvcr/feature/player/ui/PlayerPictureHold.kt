package com.pocketvcr.feature.player.ui

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.deck.DeckSession
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.media.MediaError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

private val Log = Logger.withTag("PlayerPictureHold")

/**
 * Lets go of the picture's videos while the player is out of sight, so a screen over it, such as the copy and its
 * preview, has them to itself, and reads them again when the player comes back. The tube shows no picture until the
 * first frame is back, as for a tape going in.
 */
internal class PlayerPictureHold(
  private val scope: CoroutineScope,
  private val session: DeckSession,
  private val live: () -> Boolean,
  private val updateDeck: ((PlayerDeckState) -> PlayerDeckState) -> Unit,
  private val fail: (MediaError) -> Unit,
) {
  private var restoring: Job? = null

  /**
   * Call once the player has left the screen, so its picture is not lost while it can still be seen.
   */
  fun hidden() {
    if (!live()) return
    restoring?.cancel()
    restoring = null
    session.putAway()
  }

  fun shown() {
    if (!live() || !session.picture.released) return
    updateDeck { it.copy(pictureAway = true) }
    restoring?.cancel()
    restoring =
      scope.launchReporting(Log, "Could not read the tape again") {
        val error = session.takeOut() ?: return@launchReporting
        updateDeck { it.copy(pictureAway = false) }
        fail(error)
      }
  }
}
