package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.mostAfterUndo
import com.pocketvcr.core.domain.tape.RemovedTape
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapeRemovals
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.TapeRestore
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext

/**
 * The tapes that were removed from the shelf and can still be put back. Each offer carries
 * the most videos the shelf held before it: what the repository counted at its removal, or what an
 * offer that was open then carried when that was more. So the offers can be taken up in either
 * order, and nothing else is remembered for an Undo.
 *
 * Each offer keeps its own time on [appScope], so it outlasts a visit away from the shelf: a guest
 * who fills the shelf from the grid and comes back inside the window is still offered the Undo, and
 * is told the shelf is full when it is refused. [closeAll] ends that time with the holder.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultTapeRemovals(
  private val repository: TapeRepository,
  private val appScope: CoroutineScope,
) : TapeRemovals {
  private val offers = UndoOffers<RemovedTape>(appScope) { repository.discard(it.tape) }
  private val open = mutableMapOf<TapeId, Offer>()
  private val mutableOffered = MutableStateFlow<List<Tape>>(emptyList())

  override val offered: StateFlow<List<Tape>> = mutableOffered

  override suspend fun remove(id: TapeId): Tape? {
    val removed = repository.remove(id) ?: return null
    val heldBefore = maxOf(removed.videosOnShelf, open.values.maxOfOrNull { it.heldBefore } ?: 0)
    // On the caller's dispatcher, so an offer ends on the thread that keeps the others.
    val lapse =
      appScope.launch(currentCoroutineContext()[ContinuationInterceptor] ?: EmptyCoroutineContext) {
        delay(TapeLimits.UndoWindow)
        // Not through [discard]: ending the offer cancels its lapse, which is this coroutine.
        end(id, lapsed = true)?.let { repository.discard(it.removed.tape) }
      }
    open[id] = Offer(removed, heldBefore, lapse)
    offers.offer(removed)
    changed()
    return removed.tape
  }

  /** A tape that cannot come back has what was kept for it deleted. */
  override suspend fun restore(
    id: TapeId,
    standing: Standing,
  ): TapeRestore? {
    val offer = end(id) ?: return null
    val tape = offer.removed.tape
    return repository.restore(tape, standing.mostAfterUndo(offer.heldBefore)).also { restored ->
      if (restored == TapeRestore.ShelfFull) repository.discard(tape)
    }
  }

  override suspend fun discard(id: TapeId) {
    end(id)?.let { repository.discard(it.removed.tape) }
  }

  override fun closeAll() {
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
