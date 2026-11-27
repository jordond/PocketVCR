package com.pocketvcr.core.domain.deck

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PlayWait
import com.pocketvcr.core.domain.tape.SourcedTape
import com.pocketvcr.core.domain.tape.Tape

/** How far putting a tape in the deck has got, in the order it gets there. */
@Immutable
sealed interface InsertStep {
  /** What is waited for before the deck can take the tape, or null when nothing is. */
  data class Waiting(
    val wait: PlayWait?,
  ) : InsertStep

  /** The videos that play were found, and the deck is about to be handed them. */
  data class Sourced(
    val sourced: SourcedTape.Ready,
  ) : InsertStep

  /** The shape the tape goes into the deck in, and the picture is shown in. */
  data class Framed(
    val frame: PictureRatio,
  ) : InsertStep
}

/** How putting a tape in the deck ended. */
@Immutable
sealed interface InsertResult {
  data object Inserted : InsertResult

  /** Nothing of the tape could be made to play, or the deck could not take what did. */
  data class Failed(
    val error: MediaError,
  ) : InsertResult

  /** A copy was stopped by the system. The videos that were added are kept, and nothing is said. */
  data object Interrupted : InsertResult
}

/**
 * Hands [Deck] the videos of a tape that play: sources them, stores the size of each
 * original that had none, settles the tape's frame and inserts them. The deck is empty
 * here: it is never loaded with a tape in it, since the list cannot be edited from the player.
 */
interface InsertTape {
  /**
   * The deck starts at [startAt] when that video plays, and at the first video otherwise. [look] is
   * read as the deck takes the tape, so a look changed while the videos were sourced goes in with it.
   * [step] is told each [InsertStep] as it is reached. With [holdPlay] the deck does not play the tape
   * once it is in ([Deck.insert]).
   */
  suspend operator fun invoke(
    tape: Tape,
    deck: Deck,
    startAt: PartId?,
    look: () -> VhsLook,
    holdPlay: Boolean = false,
    step: (InsertStep) -> Unit,
  ): InsertResult
}
