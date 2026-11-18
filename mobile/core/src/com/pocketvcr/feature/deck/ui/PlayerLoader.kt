package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.tape.PlayWait
import com.pocketvcr.core.domain.tape.SettleFrame
import com.pocketvcr.core.domain.tape.SourceParts
import com.pocketvcr.core.domain.tape.SourcedTape
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.ui.navigation.PlayerEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Hands the deck the videos of a tape that play, and says what it waits for meanwhile. A copy
 * that was interrupted ends the load quietly, without a dialog: a system stop keeps the videos that
 * were added, and the player's own Cancel never reaches here, because it cancels the load itself.
 */
internal class PlayerLoader(
  private val scope: CoroutineScope,
  private val appScope: CoroutineScope,
  private val repository: TapeRepository,
  private val sources: SourceParts,
  private val settleFrame: SettleFrame,
  private val deck: Deck,
  private val feedback: DeckFeedback,
  private val contents: PlayerContents,
  private val gate: TakeoverGate,
  private val state: StateFlow<PlayerModel.State>,
  private val update: ((PlayerModel.State) -> PlayerModel.State) -> Unit,
  private val leaving: () -> Boolean,
  private val leave: () -> Unit,
  private val fail: (MediaError?) -> Unit,
  private val takeover: () -> Unit,
  private val entry: () -> PlayerEntry,
  private val tapeId: () -> TapeId?,
) {
  private var job: Job? = null

  /** The videos the deck was handed, as they play: fitted to what was found. */
  var handed = emptyList<TapePart>()
    private set

  fun cancel() {
    job?.cancel()
  }

  /**
   * Hands the deck the videos of [from], or of the tape as the shelf has it now, that play. The deck
   * is empty here: it is never loaded with a tape in it, since the list cannot be edited from the player.
   */
  fun load(from: Tape? = null) {
    if (leaving()) return
    feedback.resume()
    job =
      scope.launch {
        val id = tapeId() ?: return@launch
        val inserting = from ?: repository.tape(id).first()
        if (inserting == null) {
          leave()
          return@launch
        }
        when (val sourced = sources(inserting, ::wait)) {
          is SourcedTape.Ready -> {
            if (leaving()) return@launch
            val frame = settled(inserting, sourced)
            update { it.copy(pictureAspect = frame.aspect) }
            val first = (entry() as? PlayerEntry.AtPart)?.let { at -> handed.indexOfFirst { it.id == at.part } }
            val error =
              deck.insert(
                sourced.parts,
                frame,
                state.value.look,
                startAt = (first ?: 0).coerceAtLeast(0),
              )
            gate.handOff()
            if (error == null) takeover() else fail(error)
          }
          is SourcedTape.Failed -> {
            if (leaving()) return@launch
            if (sourced.error == MediaError.Interrupted) {
              leave()
              return@launch
            }
            gate.handOff()
            fail(sourced.error)
          }
        }
      }
  }

  /**
   * What the player learned of the tape's videos: which play, how long each is, and the size of the
   * original of each that had none stored. The sizes are stored before the frame is read, so a tape
   * whose frame was provisional goes into the deck in the shape of its first video, which is
   * what this gives, and what the picture is then shown in. The write is the app's, so leaving meanwhile does not lose it.
   */
  private suspend fun settled(
    inserting: Tape,
    sourced: SourcedTape.Ready,
  ): PictureRatio {
    handed = sourced.parts.map { it.part }
    update { it.copy(playing = handed.map(TapePart::id)) }
    contents.loaded(inserting, sourced)
    appScope.launch { sourced.sizes.forEach { (part, size) -> repository.setDisplaySize(part, size) } }.join()
    return settleFrame(repository.tape(inserting.id).first() ?: inserting).frame
  }

  private fun wait(waiting: PlayWait?) =
    update {
      it.copy(
        wait =
          when (waiting) {
            null -> null
            PlayWait.Waiting -> PlayerWait(PlayerWait.Reason.Waiting, fraction = 0f)
            is PlayWait.Downloading -> PlayerWait(PlayerWait.Reason.Downloading, waiting.fraction)
            is PlayWait.Copying -> PlayerWait(PlayerWait.Reason.Copying, waiting.fraction)
          },
      )
    }
}
