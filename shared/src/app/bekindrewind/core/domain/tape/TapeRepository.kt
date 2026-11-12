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
}
