package com.pocketvcr.core.model.tape.play

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import kotlin.time.Duration

@Immutable
internal sealed interface PlaybackOutcome {
  /**
   * Gives the videos that play in [parts], in order, each from the file it plays from. [gone] cannot be
   * reached. [unplayed] could be reached and not made to play this time: one that does not read, or whose
   * download or copy failed. On a tape of several they are skipped, as those that are gone are, and the
   * others play.
   */
  data class Ready(
    val parts: List<PartToPlay>,
    val gone: Set<PartId>,
    val unplayed: Set<PartId>,
    // The videos that may be outside a limited photo selection.
    val outside: Set<PartId>,
    // Current length of each video. The stored trims are fitted to it.
    val probed: Map<PartId, Duration>,
    // Size of each part's original, for the parts that had none stored.
    val sizes: Map<PartId, IntSize>,
  ) : PlaybackOutcome

  data class Failed(
    val error: MediaError,
  ) : PlaybackOutcome
}
