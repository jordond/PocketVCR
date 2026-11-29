package com.pocketvcr.core.model.deck

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError

@Immutable
internal sealed interface InsertOutcome {
  data object Inserted : InsertOutcome

  /**
   * Nothing of the tape could be made to play, or the deck could not take what did.
   */
  data class Failed(
    val error: MediaError,
  ) : InsertOutcome

  /**
   * A copy was stopped by the system. The videos that were added are kept, and nothing is said.
   */
  data object Interrupted : InsertOutcome
}
