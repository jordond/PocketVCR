package com.pocketvcr.feature.library.domain

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.takeOff
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.files.VideoDownloads
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Log = Logger.withTag("PrepareParts")

/** What a part of a live add that could not be prepared costs the tape. */
internal enum class Verdict {
  /** A video the add put on the tape: it comes off, and the others stay. */
  TakeOff,

  /** A video the tape already had: the whole add is undone. */
  Revert,

  /** A video the tape already had that is gone or cannot be reached: it stays as it is, and the others are added. */
  LeaveOut,
}

/**
 * What a live add takes off a tape when it fails or is cancelled: only the videos it put there,
 * and the tape only when it made it.
 */
@Inject
internal class PrepareFailures(
  private val repository: TapeRepository,
  private val access: VideoAccess,
  private val downloads: VideoDownloads,
  private val labels: TapeLabels,
) {
  suspend fun judge(
    batch: Batch,
    part: TapePart,
  ): Verdict =
    when {
      part.id in batch.added -> Verdict.TakeOff
      unreachable(part.video) -> Verdict.LeaveOut
      else -> Verdict.Revert
    }

  /** The ones of [parts] whose video is still there, since a video that is gone cannot be prepared. */
  suspend fun reachable(parts: List<TapePart>): List<TapePart> {
    if (parts.isEmpty()) return parts
    val gone = access.missing(parts.map { it.video })
    return parts.filter { it.video !in gone }
  }

  /** Gone, or still only in iCloud after the try to fetch it. */
  private suspend fun unreachable(video: VideoRef): Boolean =
    access.missing(listOf(video)).isNotEmpty() || downloads.pending(video) != null

  /**
   * A tape the add made that is left with other videos takes its date, frame and label picture
   * from the first of them when the one that went was what they came from. Once begun, the
   * video comes off and the tape is settled whatever is cancelled meanwhile, so that a video the
   * card names as failed is never left on the tape. Only the database edits are held to the end:
   * deleting what was kept for a tape that went, and the new label picture, can be cut short, since
   * a label delete can wait on another tape's label being made through an iCloud download, and the
   * launch sweep takes what a cut-short delete leaves.
   */
  suspend fun takeOff(
    batch: Batch,
    part: PartId,
  ) {
    when (val left = withContext(NonCancellable) { takeOffAndSettle(batch, part) }) {
      Left.AsItWas -> Unit
      Left.NewFirstVideo -> quietly("Taking the label picture again") { labels.update(batch.tape) }
      is Left.TapeGone -> left.tape?.let { repository.discard(it) }
    }
  }

  /** What the tape is left as once a video came off. */
  private sealed interface Left {
    /** Nothing else is to be done. */
    data object AsItWas : Left

    /** It has a new first video, whose label picture is then to be taken. */
    data object NewFirstVideo : Left

    /** It came off the shelf, and what was kept for [tape] is then to be deleted; null when it was already gone. */
    data class TapeGone(
      val tape: Tape?,
    ) : Left
  }

  private suspend fun takeOffAndSettle(
    batch: Batch,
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
    try {
      block()
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      Log.w(failure) { "$what failed" }
    }
  }

  /** The tape exactly as it was before the add: the added videos off, and a tape the add made gone. */
  suspend fun putBack(batch: Batch) {
    repository.takeOff(batch.tape, batch.added.toList())
    removeTapeIfOnlyOurs(batch)?.tape?.let { repository.discard(it) }
  }

  /**
   * A tape this add made comes off only when every part left on it is one that is going, so a later
   * add's videos keep it. Null when it stays; the caller deletes what was kept for it.
   */
  private suspend fun removeTapeIfOnlyOurs(
    batch: Batch,
    going: Set<PartId> = batch.added,
  ): Left.TapeGone? {
    if (!batch.createdTape) return null
    val tape = repository.tape(batch.tape).first() ?: return Left.TapeGone(null)
    if (!tape.parts.all { it.id in going }) return null
    repository.remove(tape.id)
    return Left.TapeGone(tape)
  }
}
