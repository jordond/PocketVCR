package app.bekindrewind.core.platform.media

import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import kotlinx.coroutines.flow.Flow

/**
 * The copies the deck plays in place of videos larger than 1080p, one for each tape, kept
 * in the app's storage until the tape leaves the shelf.
 */
interface TapeCopies {
  /**
   * The copy stored for [tape], or null when there is none. A copy that was being made when the
   * app closed is found too, and does not play.
   */
  suspend fun find(tape: TapeId): VideoRef?

  /**
   * Makes the copy of [video] for [tape] while the flow is collected, ending in
   * [ExportProgress.Finished] with the copy or in [ExportProgress.Failed]. A copy that fails or
   * is cancelled leaves nothing behind.
   */
  fun make(
    tape: TapeId,
    video: VideoRef,
    info: VideoInfo,
  ): Flow<ExportProgress>

  suspend fun delete(tape: TapeId)

  /** Deletes every stored copy that is not of one of [tapes]. */
  suspend fun deleteAllExcept(tapes: Set<TapeId>)
}
