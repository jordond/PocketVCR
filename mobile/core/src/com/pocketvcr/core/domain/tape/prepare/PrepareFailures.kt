package com.pocketvcr.core.domain.tape.prepare

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.domain.tape.takeOff
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.video.VideoAccess
import com.pocketvcr.core.platform.video.VideoDownloads
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Log = Logger.withTag("PrepareParts")

internal enum class FailureVerdict {
  /**
   * A video the add put on the tape: it comes off, and the others stay.
   */
  TakeOff,

  /**
   * A video the tape already had: the whole add is undone.
   */
  Revert,

  /**
   * A video the tape already had that is gone or out of reach: it stays as it is, and the others are added.
   */
  LeaveOut,
}

@Inject
internal class PrepareFailures(
  private val repository: TapeRepository,
  private val access: VideoAccess,
  private val downloads: VideoDownloads,
  private val labels: TapeLabels,
) {
  suspend fun judge(
    batch: RunningBatch,
    part: TapePart,
  ): FailureVerdict =
    when {
      part.id in batch.added -> FailureVerdict.TakeOff
      unreachable(part.video) -> FailureVerdict.LeaveOut
      else -> FailureVerdict.Revert
    }

  suspend fun reachable(parts: List<TapePart>): List<TapePart> {
    if (parts.isEmpty()) return parts
    val gone = access.missing(parts.map { it.video })
    return parts.filter { it.video !in gone }
  }

  private suspend fun unreachable(video: VideoRef): Boolean =
    access.missing(listOf(video)).isNotEmpty() || downloads.pending(video) != null

  /**
   * Takes [part] off. A tape the add made that is left with other videos takes its date, frame and label picture from
   * the first of them when the one that went was what they came from. Once begun, the video comes off and the tape is
   * settled whatever is cancelled meanwhile, so a video the card names as failed is never left on the tape. Only the
   * database edits are held to the end. Deleting what was kept for a tape that went, and the new label picture, can be
   * cut short: a label delete can wait on another tape's label being made through an iCloud download, and the launch
   * sweep takes what a cut-short delete leaves.
   */
  suspend fun takeOff(
    batch: RunningBatch,
    part: PartId,
  ) {
    when (val left = withContext(NonCancellable) { takeOffAndSettle(batch, part) }) {
      Left.AsItWas -> Unit
      Left.NewFirstVideo -> quietly("Taking the label picture again") { labels.update(batch.tape) }
      is Left.TapeGone -> left.tape?.let { repository.discard(it) }
    }
  }

  private sealed interface Left {
    data object AsItWas : Left

    // Its label picture is then to be taken again.
    data object NewFirstVideo : Left

    // What was kept for [tape] is then to be deleted. Null when the tape was already gone.
    data class TapeGone(
      val tape: Tape?,
    ) : Left
  }

  private suspend fun takeOffAndSettle(
    batch: RunningBatch,
    part: PartId,
  ): Left {
    repository.takeOff(batch.tape, listOf(part))
    removeTapeIfOnlyOurs(batch, setOf(part))?.let { return it }
    if (!batch.createdTape || part != batch.firstVideo) return Left.AsItWas
    val first =
      repository
        .tape(batch.tape)
        .first()
        ?.parts
        ?.firstOrNull() ?: return Left.AsItWas
    batch.firstVideo = first.id
    repository.settleFromFirstVideo(batch.tape)
    return Left.NewFirstVideo
  }

  private suspend fun quietly(
    what: String,
    block: suspend () -> Unit,
  ) {
    nullOnFailure(Log, "$what failed") { block() }
  }

  /**
   * Takes the added videos off, and a tape the add made goes.
   */
  suspend fun putBack(batch: RunningBatch) {
    repository.takeOff(batch.tape, batch.added.toList())
    removeTapeIfOnlyOurs(batch)?.tape?.let { repository.discard(it) }
  }

  /**
   * Removes a tape this add made only when every part left on it is going, so a later add's videos keep it. Null when
   * it stays. The caller deletes what was kept for it.
   */
  private suspend fun removeTapeIfOnlyOurs(
    batch: RunningBatch,
    going: Set<PartId> = batch.added,
  ): Left.TapeGone? {
    if (!batch.createdTape) return null
    val tape = repository.tape(batch.tape).first() ?: return Left.TapeGone(null)
    if (!tape.parts.all { it.id in going }) return null
    repository.remove(tape.id)
    return Left.TapeGone(tape)
  }
}
