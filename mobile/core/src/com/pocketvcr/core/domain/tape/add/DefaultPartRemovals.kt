package com.pocketvcr.core.domain.tape.add

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.domain.tape.shelf.UndoOffers
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.membership.mostAfterUndo
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PartRestoreOutcome
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.TapeId
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private val Log = Logger.withTag("DefaultPartRemovals")

/**
 * Deletes what an offer kept, when it ends without being taken up, on [appScope], as the holder may be gone.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultPartRemovals(
  private val repository: TapeRepository,
  private val prepare: PrepareParts,
  appScope: CoroutineScope,
  private val onOffer: VideosOnOffer,
) : PartRemovals {
  private val offers =
    UndoOffers<RemovedPart>(appScope) {
      release(it)
      repository.discardPart(it)
    }
  private val ender: () -> Unit = offers::closeOpen

  override suspend fun takeOff(
    tape: TapeId,
    part: PartId,
    failed: Boolean,
  ): RemovedPart? {
    val removed = repository.removePart(tape, part, onOffer::hold) ?: return null
    if (failed) prepare.dismiss(part)
    if (offers.offer(removed)) onOffer.endOnClear(ender)
    return removed
  }

  override suspend fun putBack(
    parts: List<RemovedPart>,
    standing: Standing,
  ): Map<PartRestoreOutcome, Int> {
    val open = parts.filter { offers.end(it) }
    val unsaid = mutableMapOf<PartRestoreOutcome, Int>()
    if (open.isEmpty()) return unsaid
    val most = standing.mostAfterUndo(heldBefore = open.maxOf { it.videosOnShelf })
    // What cannot come back is deleted once every video was tried, so a write that fails part-way
    // leaves the ones that did not go back on offer, and what is said of them is said on the next try.
    // The writes are not cancelled with the caller, so a video that went back is never offered again.
    val back = mutableSetOf<RemovedPart>()
    val refused = mutableListOf<RemovedPart>()
    var tried = false
    withContext(NonCancellable) {
      try {
        open.asReversed().forEach { part ->
          when (val restored = repository.restorePart(part, most)) {
            PartRestoreOutcome.Restored -> {
              back += part
              release(part)
              if (!part.part.ready) prepare.retry(part.part.id)
            }
            PartRestoreOutcome.TapeGone -> {
              refused += part
            }
            PartRestoreOutcome.AlreadyOnTape, PartRestoreOutcome.TapeFull, PartRestoreOutcome.ShelfFull -> {
              refused += part
              unsaid[restored] = (unsaid[restored] ?: 0) + 1
            }
          }
        }
        tried = true
      } finally {
        if (!tried) open.filterNot { it in back }.forEach { if (offers.offer(it)) onOffer.endOnClear(ender) }
      }
      // Each on its own, so one that cannot be deleted leaves the others deleted and what is said.
      refused.forEach(::release)
      refused.forEach { part ->
        nullOnFailure(Log, "Could not delete a video that could not be put back") { repository.discardPart(part) }
      }
    }
    return unsaid
  }

  override fun onOffer(parts: List<RemovedPart>): List<RemovedPart> = parts.filter { it in offers }

  override suspend fun discard(parts: List<RemovedPart>) {
    // All released first: a discard that fails or is cut short leaves no ended offer holding its video.
    val ended = parts.filter { offers.end(it) }
    ended.forEach(::release)
    ended.forEach { repository.discardPart(it) }
  }

  private fun release(part: RemovedPart) = onOffer.release(listOf(part.part.video))

  override fun closeAll() {
    onOffer.stopEndingOnClear(ender)
    offers.closeAll()
  }
}
