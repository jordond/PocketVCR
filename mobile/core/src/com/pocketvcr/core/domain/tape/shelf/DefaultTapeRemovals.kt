package com.pocketvcr.core.domain.tape.shelf

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.membership.mostAfterUndo
import com.pocketvcr.core.model.tape.RemovedTape
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapeRestoreOutcome
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext

private val Log = Logger.withTag("DefaultTapeRemovals")

/**
 * Gives each offer the most videos the shelf held before it: what the repository counted at its removal, or what an
 * offer open then carried when that was more. So the offers can be taken up in either order, and nothing else is
 * remembered for an Undo.
 *
 * Each offer keeps its own time on [appScope], so it outlasts a visit away from the shelf: a guest who fills the shelf
 * from the grid and comes back inside the window is still offered the Undo, and is told the shelf is full when it is
 * refused. [closeAll] ends that time with the holder.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultTapeRemovals(
  private val repository: TapeRepository,
  private val appScope: CoroutineScope,
  private val onOffer: VideosOnOffer,
) : TapeRemovals {
  private val offers =
    UndoOffers<RemovedTape>(appScope) {
      release(it)
      repository.discard(it.tape)
    }
  private val open = mutableMapOf<TapeId, Offer>()
  private val ender: () -> Unit = ::endOpen
  private var offersMade = 0L

  // Offers taken up whose put-back is being written still count for a removal meanwhile.
  private val restoring = mutableMapOf<TapeId, Offer>()
  private val mutableOffered = MutableStateFlow<List<Tape>>(emptyList())

  override val offered: StateFlow<List<Tape>> = mutableOffered

  override suspend fun remove(id: TapeId): Tape? {
    val removed = repository.remove(id, onOffer::hold) ?: return null
    if (!offers.offer(removed)) return removed.tape
    onOffer.endOnClear(ender)
    val heldBefore = maxOf(removed.videosOnShelf, (open.values + restoring.values).maxOfOrNull { it.heldBefore } ?: 0)
    open[id] = Offer(removed, heldBefore, lapseOf(id), offersMade++)
    changed()
    return removed.tape
  }

  // On the caller's dispatcher, so an offer ends on the thread that keeps the others.
  private suspend fun lapseOf(id: TapeId): Job =
    appScope.launch(currentCoroutineContext()[ContinuationInterceptor] ?: EmptyCoroutineContext) {
      delay(TapeLimits.UndoWindow)
      // Not through [discard]: ending the offer cancels its lapse, which is this coroutine. What a
      // discard that fails leaves is swept at the next launch.
      end(id, lapsed = true)?.let { offer ->
        release(offer.removed)
        nullOnFailure(Log, "Could not delete a tape whose Undo lapsed") { repository.discard(offer.removed.tape) }
      }
    }

  /**
   * Deletes what was kept for a tape that cannot come back. A put-back that cannot be written throws, and the tape is
   * offered again in its place, for a whole window. The write is not cancelled with the caller: a tape that went back
   * is never offered again, so what was kept for it is never deleted from under it.
   */
  override suspend fun restore(
    id: TapeId,
    standing: Standing,
  ): TapeRestoreOutcome? {
    val offer = end(id) ?: return null
    val tape = offer.removed.tape
    var written = false
    restoring[id] = offer
    try {
      val restored =
        withContext(NonCancellable) {
          repository.restore(tape, standing.mostAfterUndo(offer.heldBefore)).also { restored ->
            // Written: the shelf holds its videos now, or the tape cannot come back.
            release(offer.removed)
            // What is left of a tape that cannot come back is swept at the next launch.
            if (restored == TapeRestoreOutcome.ShelfFull) {
              nullOnFailure(Log, "Could not delete a tape that could not be put back") { repository.discard(tape) }
            }
          }
        }
      written = true
      return restored
    } finally {
      restoring.remove(id)
      if (!written) offerAgain(id, offer)
    }
  }

  private suspend fun offerAgain(
    id: TapeId,
    offer: Offer,
  ) {
    if (!offers.offer(offer.removed)) return
    onOffer.endOnClear(ender)
    open[id] = Offer(offer.removed, offer.heldBefore, lapseOf(id), offer.made)
    changed()
  }

  override suspend fun discard(id: TapeId) {
    end(id)?.let { offer ->
      release(offer.removed)
      repository.discard(offer.removed.tape)
    }
  }

  private fun release(removed: RemovedTape) = onOffer.release(removed.tape.parts.map { it.video })

  override fun closeAll() {
    onOffer.stopEndingOnClear(ender)
    endOpen()
    offers.closeAll()
  }

  /**
   * Ends the open offers when the shelf is cleared. Unlike [closeAll] it goes on offering, since the holder is still
   * there.
   */
  private fun endOpen() {
    open.values.forEach { it.lapse.cancel() }
    open.clear()
    offers.closeOpen()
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
    mutableOffered.value = open.values.sortedBy { it.made }.map { it.removed.tape }
  }

  private class Offer(
    val removed: RemovedTape,
    val heldBefore: Int,
    val lapse: Job,
    // The order the offers were made in, which an offer made again keeps.
    val made: Long,
  )
}
