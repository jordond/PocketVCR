package app.bekindrewind.core.domain.tape

import app.bekindrewind.core.domain.look.VhsLook
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration
import kotlin.time.Instant

/** The tape shelf. What stores it is not known above the data layer. */
interface TapeRepository {
  /** Every tape, the newest first, and every change to them. */
  val tapes: Flow<List<Tape>>

  /** One tape, and every change to it, or null when it is not on the shelf. */
  fun tape(id: TapeId): Flow<Tape?>

  /**
   * Returns the tape already on the shelf when [video] is one. A new tape gets the next
   * [Sleeve] in rotation.
   */
  suspend fun add(
    video: VideoRef,
    duration: Duration,
    recordedAt: Instant? = null,
  ): Tape

  /** Changes the name and the sleeve in one write. A null [name] puts the tape back to its date. */
  suspend fun relabel(
    id: TapeId,
    name: String?,
    sleeve: Sleeve,
  )

  suspend fun setRecordedAt(
    id: TapeId,
    recordedAt: Instant,
  )

  suspend fun setLook(
    id: TapeId,
    look: VhsLook,
  )

  /** Stamps the tape as played now, and not rewound. */
  suspend fun markPlayed(id: TapeId)

  suspend fun markEjected(
    id: TapeId,
    rewound: Boolean,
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

  /** Removes every tape and what the app kept for them: labels and kept videos. */
  suspend fun clear()
}
