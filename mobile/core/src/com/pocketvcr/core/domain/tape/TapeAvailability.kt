package com.pocketvcr.core.domain.tape

import androidx.compose.runtime.Immutable

/** The videos of a tape that cannot be reached any more. */
@Immutable
data class PartLoss(
  val gone: Set<PartId> = emptySet(),
  /** The gone videos the user may have left out of a limited selection, so choosing more could bring them back. */
  val outside: Set<PartId> = emptySet(),
) {
  val none: Boolean
    get() = gone.isEmpty()

  companion object {
    val None = PartLoss()
  }
}

/** Says which videos of a tape are gone. Nothing is opened to find out. */
interface TapeAvailability {
  suspend fun lost(tape: Tape): PartLoss

  /** The loss of each of [tapes] that has lost a video. A tape with none gone has no entry. */
  suspend fun lost(tapes: List<Tape>): Map<TapeId, PartLoss>
}
