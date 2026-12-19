package com.pocketvcr.core.domain.tape

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.add.NewPartReader
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.domain.tape.shelf.UndoOffers
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PartReplaceOutcome
import com.pocketvcr.core.model.tape.ReplaceVideoOutcome
import com.pocketvcr.core.model.tape.ReplacedVideo
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.pictures.PartPictures
import com.pocketvcr.core.platform.video.VideoIdentity
import com.pocketvcr.core.platform.video.matchKey
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val Log = Logger.withTag("DefaultReplaceVideo")

/**
 * Takes two lengths this close as one video read again, as after a download in another app.
 */
internal val SameLength: Duration = 1.seconds

/**
 * Keeps the part's trim when the new video's length is within [SameLength] of the old one's, and clears it otherwise.
 * The part is stored not ready, so the queue prepares it, with its copy when the tape's rule wants one. The part's
 * picture is made again, and the label's too when the part is first.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultReplaceVideo(
  private val repository: TapeRepository,
  private val reader: NewPartReader,
  private val identity: VideoIdentity,
  private val prepare: PrepareParts,
  private val labels: TapeLabels,
  private val pictures: PartPictures,
  appScope: CoroutineScope,
  private val onOffer: VideosOnOffer,
) : ReplaceVideo {
  private val offers =
    UndoOffers<ReplacedVideo>(appScope) {
      release(it)
      repository.discardReplaced(it)
    }
  private val ender: () -> Unit = offers::closeOpen

  override suspend fun invoke(
    tape: TapeId,
    part: PartId,
    video: VideoRef,
  ): ReplaceVideoOutcome {
    val current = repository.tape(tape).first() ?: return ReplaceVideoOutcome.Gone
    val old = current.parts.firstOrNull { it.id == part } ?: return ReplaceVideoOutcome.Gone
    val key = identity.matchKey(video)
    if (key != null && current.parts.any { it.id != part && identity.matchKey(it.video) == key }) {
      return ReplaceVideoOutcome.AlreadyOnTape
    }
    val read = reader.read(video)?.part ?: return ReplaceVideoOutcome.Unreadable
    val keepTrim = (read.sourceLength - old.sourceLength).absoluteValue <= SameLength
    val outcome =
      repository.replaceVideo(
        tape,
        part,
        read.video,
        read.sourceLength,
        read.displaySize,
        read.recordedAt,
        keepTrim,
        onOffer::hold,
      )
    when (outcome) {
      PartReplaceOutcome.Gone -> return ReplaceVideoOutcome.Gone
      PartReplaceOutcome.AlreadyOnTape -> return ReplaceVideoOutcome.AlreadyOnTape
      PartReplaceOutcome.Replaced -> Unit
    }
    val undoable = ReplacedVideo(tape, old, read.video, trimCleared = old.trimmed && !keepTrim)
    if (offers.offer(undoable)) onOffer.endOnClear(ender)
    // Lets go of a failure or a stop the old video left, so the queue takes the new one up.
    prepare.retry(part)
    val replaced = repository.tape(tape).first()
    replaced?.parts?.firstOrNull { it.id == part }?.let { pictures.picture(it) }
    if (replaced?.parts?.first()?.id == part) labels.picture(replaced)
    return ReplaceVideoOutcome.Replaced(undoable)
  }

  // Not cancelled with the caller once begun, so a video that went back is never offered again.
  override suspend fun undo(replaced: ReplacedVideo): Boolean {
    if (!offers.end(replaced)) return true
    return withContext(NonCancellable) {
      var written = false
      val outcome =
        try {
          repository.putVideoBack(replaced).also { written = true }
        } finally {
          if (!written && offers.offer(replaced)) onOffer.endOnClear(ender)
        }
      release(replaced)
      if (outcome == PartReplaceOutcome.Replaced) {
        val part = replaced.before.id
        prepare.abandon(part)
        if (!replaced.before.ready) prepare.retry(part)
      } else {
        nullOnFailure(Log, "Could not delete what an undo that was refused kept") {
          repository.discardReplaced(replaced)
        }
      }
      outcome != PartReplaceOutcome.AlreadyOnTape
    }
  }

  override suspend fun discard(replaced: ReplacedVideo) {
    if (!offers.end(replaced)) return
    release(replaced)
    repository.discardReplaced(replaced)
  }

  private fun release(replaced: ReplacedVideo) = onOffer.release(listOf(replaced.before.video))

  override fun closeAll() {
    onOffer.stopEndingOnClear(ender)
    offers.closeAll()
  }
}
