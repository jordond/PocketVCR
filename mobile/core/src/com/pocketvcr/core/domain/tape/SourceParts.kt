package com.pocketvcr.core.domain.tape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.platform.media.MediaError
import kotlin.time.Duration

/** How many videos are probed, or have their pictures made, at once. */
internal const val ProbesAtOnce = 4

/** What loading a tape for the deck waits for. */
@Immutable
sealed interface PlayWait {
  /** A copy waits behind other videos being made ready, or an export that is running. */
  data object Waiting : PlayWait

  data class Downloading(
    val fraction: Float,
  ) : PlayWait

  data class Copying(
    val fraction: Float,
  ) : PlayWait
}

/** What the deck is given for a tape, and what the list learns on the way. */
@Immutable
sealed interface SourcedTape {
  /**
   * [parts] are the videos that play, in order, each from the file it plays from. [gone] are those
   * that cannot be reached. [unplayed] are those that could be reached and not made to play
   * this time: one that does not read, or whose download or copy failed. On a tape of several they
   * are skipped, as those that are gone are, and the others play.
   */
  data class Ready(
    val parts: List<PartToPlay>,
    val gone: Set<PartId>,
    val unplayed: Set<PartId>,
    /** The videos that may be outside a limited photo selection. */
    val outside: Set<PartId>,
    /** How long each video is now, by part, which the stored trims are fitted to. */
    val probed: Map<PartId, Duration>,
    /** The size of the original of each part that had none stored. */
    val sizes: Map<PartId, IntSize>,
  ) : SourcedTape

  /** Nothing of the tape could be made to play. */
  data class Failed(
    val error: MediaError,
  ) : SourcedTape
}

/**
 * Finds what the deck plays for each video of a tape: its prepared copy for a tape of several
 * and for a trimmed video, and the video itself for a tape of one whole video unless that is over
 * 1080p. A copy that is missing or does not play is made again by the queue that prepares
 * videos, never trusted because the part says it is ready. Each video is read once.
 */
interface SourceParts {
  /** [wait] is told what is waited for, and null when nothing is. */
  suspend operator fun invoke(
    tape: Tape,
    wait: (PlayWait?) -> Unit,
  ): SourcedTape
}
