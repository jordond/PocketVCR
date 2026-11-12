package app.bekindrewind.core.domain.tape

import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration

/** The tape shelf. What stores it is not known above the data layer. */
interface TapeRepository {
  /** Every tape, the newest first, and every change to them. */
  val tapes: Flow<List<Tape>>

  suspend fun add(
    video: VideoRef,
    duration: Duration,
  ): Tape

  suspend fun rename(
    id: TapeId,
    name: String,
  )

  suspend fun remove(id: TapeId)

  /** Puts back a tape that was removed, as it was. */
  suspend fun restore(tape: Tape)

  /** Deletes what the app kept for a removed [tape], once it can no longer be restored. */
  suspend fun discard(tape: Tape)

  /**
   * Deletes what the app kept for tapes that are not on the shelf. A removal leaves that behind
   * when the app closes before [discard].
   */
  suspend fun sweep()
}
