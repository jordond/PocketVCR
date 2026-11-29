package com.pocketvcr.core.model.tape.add

import com.pocketvcr.core.model.tape.Tape

internal sealed interface AddTapeOutcome {
  data class Added(
    val tape: Tape,
  ) : AddTapeOutcome

  /**
   * The video is already the only one on a tape on the shelf.
   */
  data class Existing(
    val tape: Tape,
  ) : AddTapeOutcome

  data object Unreadable : AddTapeOutcome

  data object ShelfFull : AddTapeOutcome
}
