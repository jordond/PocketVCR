package com.pocketvcr.core.domain.tape.shelf

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.RemovedTape
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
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
 * Each offer keeps its own time on [appScope], so it outlasts a visit away from the shelf. [closeAll] ends that time
 * with the holder.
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

  private val mutableOffered = MutableStateFlow<List<Tape>>(emptyList())

  override val offered: StateFlow<List<Tape>> = mutableOffered

  private val mutableLastCopies = MutableStateFlow<Set<TapeId>>(emptySet())

  override val lastCopies: StateFlow<Set<TapeId>> = mutableLastCopies

  override suspend fun remove(
    id: TapeId,
    lastCopy: Boolean,
  ): Tape? {
    val removed = repository.remove(id, onOffer::hold) ?: return null
    if (!offers.offer(removed)) return removed.tape
    onOffer.endOnClear(ender)
    open[id] = Offer(removed, lapseOf(id), offersMade++, lastCopy)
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
   * Throws when the put-back cannot be written, and offers the tape again in its place, for a whole window. The
   * write is not cancelled with the caller: a tape that went back is never offered again, so what was kept for it is
   * never deleted from under it.
   */
  override suspend fun restore(id: TapeId) {
    val offer = end(id) ?: return
    var written = false
    try {
      withContext(NonCancellable) {
        repository.restore(offer.removed.tape)
        // Written: the shelf holds its videos now.
        release(offer.removed)
      }
      written = true
    } finally {
      if (!written) offerAgain(id, offer)
    }
  }

  private suspend fun offerAgain(
    id: TapeId,
    offer: Offer,
  ) {
    if (!offers.offer(offer.removed)) return
    onOffer.endOnClear(ender)
    open[id] = Offer(offer.removed, lapseOf(id), offer.made, offer.lastCopy)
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

  // Marks the last copies first, so an offer never shows without its mark.
  private fun changed() {
    mutableLastCopies.value = open.filterValues { it.lastCopy }.keys.toSet()
    mutableOffered.value = open.values.sortedBy { it.made }.map { it.removed.tape }
  }

  private class Offer(
    val removed: RemovedTape,
    val lapse: Job,
    // Sequence number of the offer. An offer made again keeps it.
    val made: Long,
    val lastCopy: Boolean,
  )
}
