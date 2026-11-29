package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.tape.TapeId
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first

/**
 * Tells `played` whether this is the first play ever, as far as the shelf knows: no tape on it has been played before.
 * It is told before the tape is marked, so a mark that fails still counts the play.
 */
@Inject
internal class MarkPlayed(
  private val repository: TapeRepository,
) {
  suspend operator fun invoke(
    id: TapeId,
    played: (first: Boolean) -> Unit,
  ) {
    played(repository.tapes.first().none { it.lastPlayedAt != null })
    repository.markPlayed(id)
  }
}
