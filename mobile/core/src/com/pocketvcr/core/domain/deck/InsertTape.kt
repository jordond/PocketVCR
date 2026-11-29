package com.pocketvcr.core.domain.deck

import com.pocketvcr.core.model.deck.InsertOutcome
import com.pocketvcr.core.model.deck.InsertStep
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape

/**
 * Hands [Deck] the videos of a tape that play: sources them, stores the size of each original that had none, settles
 * the tape's frame and inserts them. The deck is always empty here, since the list cannot be edited from the player.
 */
internal interface InsertTape {
  /**
   * Starts the deck at [startAt] when that video plays, and at the first video otherwise. Reads [look] as the deck
   * takes the tape, so a look changed while the videos were sourced goes in with it. With [holdPlay] the deck does not
   * play the tape once it is in ([Deck.insert]).
   */
  suspend operator fun invoke(
    tape: Tape,
    deck: Deck,
    startAt: PartId?,
    look: () -> VhsLook,
    holdPlay: Boolean = false,
    step: (InsertStep) -> Unit,
  ): InsertOutcome
}
