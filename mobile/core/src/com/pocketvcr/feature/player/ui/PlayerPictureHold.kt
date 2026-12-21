package com.pocketvcr.feature.player.ui

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.deck.DeckSession
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.media.MediaError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

private val Log = Logger.withTag("PlayerPictureHold")

/**
 * Lets go of the picture's videos while the player is covered, so a screen over it, such as the copy and its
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
   * Call once another screen covers the player, so its picture is not lost while it can still be seen.
   */
  fun hidden() {
    if (!live()) return
    restoring?.cancel()
    restoring = null
    session.putAway()
  }

  fun shown() {
    if (!live()) return
    restoring?.cancel()
    restoring =
      scope.launchReporting(Log, "Could not read the tape again", onFailure = ::uncover) {
        if (session.picture.released) updateDeck { it.copy(pictureAway = true) }
        // Asked even with the videos still held: a load under way may yet let go of them.
        val error = session.takeOut() ?: return@launchReporting
        uncover()
        fail(error)
      }
  }

  private fun uncover() = updateDeck { it.copy(pictureAway = false) }
}
