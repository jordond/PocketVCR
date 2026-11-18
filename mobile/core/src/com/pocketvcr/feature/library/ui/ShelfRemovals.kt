package com.pocketvcr.feature.library.ui

import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.mostAfterUndo
import com.pocketvcr.core.domain.tape.RemovedTape
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.TapeRestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The tapes that were removed from the shelf and can still be put back. Each offer carries
 * the most videos the shelf held before it: what the repository counted at its removal, or what an
 * offer that was open then carried when that was more. So the offers can be taken up in either
 * order, and nothing else is remembered for an Undo.
 *
 * Each offer keeps its own time on [scope], so it outlasts a visit away from the shelf: a guest who
 * fills the shelf from the grid and comes back inside the window is still offered the Undo, and is
 * told the shelf is full when it is refused.
 */
internal class ShelfRemovals(
  private val repository: TapeRepository,
  appScope: CoroutineScope,
  private val scope: CoroutineScope,
) {
  private val offers = UndoOffers<RemovedTape>(appScope) { repository.discard(it.tape) }
  private val open = mutableMapOf<TapeId, Offer>()
  private val mutableOffered = MutableStateFlow<List<Tape>>(emptyList())

  /** The removed tapes that can still be put back, oldest first. */
  val offered: StateFlow<List<Tape>> = mutableOffered

  /** Takes tape [id] off the shelf and offers to put it back. Null when it was not on the shelf. */
  suspend fun remove(id: TapeId): Tape? {
    val removed = repository.remove(id) ?: return null
    val heldBefore = maxOf(removed.videosOnShelf, open.values.maxOfOrNull { it.heldBefore } ?: 0)
    val lapse =
      scope.launch {
        delay(TapeLimits.UndoWindow)
        // Not through [discard]: ending the offer cancels its lapse, which is this coroutine.
        end(id, lapsed = true)?.let { repository.discard(it.removed.tape) }
      }
    open[id] = Offer(removed, heldBefore, lapse)
    offers.offer(removed)
    changed()
    return removed.tape
  }

  /**
   * Puts the tape back, unless a guest's shelf would then hold more than its limit and more than it
   * held before the removal, when the tape cannot come back and what was kept for it is
   * deleted. Null when the offer had ended.
   */
  suspend fun restore(
    id: TapeId,
    standing: Standing,
  ): TapeRestore? {
    val offer = end(id) ?: return null
    val tape = offer.removed.tape
    return repository.restore(tape, standing.mostAfterUndo(offer.heldBefore)).also { restored ->
      if (restored == TapeRestore.ShelfFull) repository.discard(tape)
    }
  }

  /** The offer closed, so the tape cannot come back. */
  suspend fun discard(id: TapeId) {
    end(id)?.let { repository.discard(it.removed.tape) }
  }

  /** The shelf is gone for good, which is the end of every offer that is still open. */
  fun closeAll() {
    open.values.forEach { it.lapse.cancel() }
    open.clear()
    offers.closeAll()
    changed()
  }

  private fun end(
    id: TapeId,
    lapsed: Boolean = false,
  ): Offer? {
    val offer = open.remove(id) ?: return null
    if (!lapsed) offer.lapse.cancel()
    changed()
    return offer.takeIf { offers.end(it.removed) }
  }

  private fun changed() {
    mutableOffered.value = open.values.map { it.removed.tape }
  }

  private class Offer(
    val removed: RemovedTape,
    val heldBefore: Int,
    val lapse: Job,
  )
}
