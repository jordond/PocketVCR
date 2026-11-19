package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.mostAfterUndo
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartRemovals
import com.pocketvcr.core.domain.tape.PartRestore
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.RemovedPart
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeRepository
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope

/** What is deleted for an offer that ends without being taken up runs on [appScope], as the holder may be gone. */
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultPartRemovals(
  private val repository: TapeRepository,
  private val prepare: PrepareParts,
  appScope: CoroutineScope,
) : PartRemovals {
  private val offers = UndoOffers<RemovedPart>(appScope) { repository.discardPart(it) }

  override suspend fun takeOff(
    tape: TapeId,
    part: PartId,
    failed: Boolean,
  ): RemovedPart? {
    val removed = repository.removePart(tape, part) ?: return null
    if (failed) prepare.dismiss(part)
    offers.offer(removed)
    return removed
  }

  override suspend fun putBack(
    parts: List<RemovedPart>,
    standing: Standing,
  ): Map<PartRestore, Int> {
    val open = parts.filter { offers.end(it) }
    val unsaid = mutableMapOf<PartRestore, Int>()
    if (open.isEmpty()) return unsaid
    val most = standing.mostAfterUndo(heldBefore = open.maxOf { it.videosOnShelf })
    open.asReversed().forEach { part ->
      when (val restored = repository.restorePart(part, most)) {
        PartRestore.Restored -> {
          if (!part.part.ready) prepare.retry(part.part.id)
        }
        PartRestore.TapeGone -> {
          repository.discardPart(part)
        }
        PartRestore.AlreadyOnTape, PartRestore.TapeFull, PartRestore.ShelfFull -> {
          repository.discardPart(part)
          unsaid[restored] = (unsaid[restored] ?: 0) + 1
        }
      }
    }
    return unsaid
  }

  override suspend fun discard(parts: List<RemovedPart>) {
    parts.filter { offers.end(it) }.forEach { repository.discardPart(it) }
  }

  override fun closeAll() = offers.closeAll()
}
