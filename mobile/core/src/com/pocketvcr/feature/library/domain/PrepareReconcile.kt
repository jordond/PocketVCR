package com.pocketvcr.feature.library.domain

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.copyRule
import com.pocketvcr.core.domain.tape.inFlight
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.media.TapeCopies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Log = Logger.withTag("PrepareParts")

/** Runs [block] and logs what it throws, so that one failure does not end the queue's work. */
internal suspend fun guarded(
  what: String,
  block: suspend () -> Unit,
) {
  try {
    block()
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (failure: Throwable) {
    Log.w(failure) { "$what failed" }
  }
}

/**
 * Keeps the queue true to the shelf: what left the shelf leaves the queue, what the shelf holds
 * unready with nothing queued is adopted through [adopt], and what failed or was stopped is taken
 * up again when it is asked for. It works on the queue's own [state], [stops] and
 * [registered] adds, and stops the [running] work of a part that left.
 */
internal class PrepareReconcile(
  private val state: MutableStateFlow<List<PreparingPart>>,
  private val stops: PrepareStops,
  private val registered: StateFlow<List<Registered>>,
  private val running: StateFlow<Map<PartId, Job>>,
  private val repository: TapeRepository,
  private val copies: TapeCopies,
  private val failures: PrepareFailures,
  private val foreground: AppForeground,
  private val scope: CoroutineScope,
  private val adopt: (Tape, List<TapePart>) -> Unit,
) {
  private val reconciling = Mutex()
  private var launched = false

  /** Takes a part out of the queue without deciding it is not wanted, as a part that left the shelf may come back. */
  private fun drop(part: PartId) {
    running.value[part]?.cancel()
    state.update { all -> all.filter { it.part != part }.withoutFinished() }
  }

  /**
   * Takes the entries of [part] that [which] names out of the queue. An entry is what kept the part
   * from being tried, so a part that had one is the queue's to take up again.
   */
  private fun letGo(
    part: PartId,
    which: (PrepareProgress) -> Boolean,
  ) {
    fun kept(entry: PreparingPart) = entry.part == part && which(entry.progress)
    val had = state.getAndUpdate { all -> all.filterNot(::kept).withoutFinished() }.any(::kept)
    if (had) stops.asked(listOf(part))
  }

  /** [PrepareParts.dismiss]. */
  fun dismiss(part: PartId) {
    letGo(part) { true }
    scope.launch { guarded("Trying a part again") { run() } }
  }

  /** [PrepareParts.retry]. */
  fun retry(part: PartId) {
    scope.launch {
      guarded("Queueing a part again") {
        // A part that was left off its tape keeps its failure, which is there to be seen and dismissed.
        if (repository.tapes.first().none { tape -> tape.parts.any { it.id == part } }) return@guarded
        letGo(part) { it is PrepareProgress.Failed || it == PrepareProgress.Stopped }
        run()
      }
    }
  }

  /**
   * The queue is read before the shelf, so a batch started in between is not dropped. A failed
   * entry outlives its part, which was taken off, and goes when its tape does. What it queues, it
   * adopts: a tape with an add in flight is left to that, a part that failed is left alone while its
   * failure is in the queue to be seen, one whose work the system stopped while the app is behind,
   * and one that was stopped and is held while its entry says so. What the user asked for is taken
   * up wherever the app is. The entry of a stop or of a failure goes when its part is ready and
   * wants no copy any more, as when its tape was cut down to one whole video or the copy was made
   * for an asker by name. A video that is gone is not queued, since it cannot be prepared. A part
   * that was queued when this began and is not any more ended meanwhile: it is not judged by the
   * shelf as it was read, and stays to be taken up by the pass its ending starts.
   */
  suspend fun run() = reconciling.withLock { reconcileOnce() }

  private suspend fun reconcileOnce() {
    val queue = state.value
    val shelf = repository.tapes.first()
    queue.forEach { entry ->
      val tape = shelf.firstOrNull { it.id == entry.tape }
      val part = tape?.parts?.firstOrNull { it.id == entry.part }
      when {
        tape == null -> drop(entry.part)
        part == null -> if (entry.progress !is PrepareProgress.Failed) drop(entry.part)
        entry.progress.inFlight || entry.progress == PrepareProgress.Ready -> Unit
        part.ready && !wantsCopy(tape, part) -> state.settle(part.id)
      }
    }
    val firstTime = !launched
    launched = true
    val before = queue.mapTo(mutableSetOf()) { it.part }
    val onShelf = shelf.flatMapTo(mutableSetOf()) { tape -> tape.parts.map { it.id } }
    stops.keepOnly(onShelf)
    shelf.forEach { tape ->
      if (registered.value.any { it.tape == null || it.tape == tape.id }) return@forEach
      val live = state.value.mapTo(mutableSetOf()) { it.part }
      val retry = stops.askedFor + if (foreground.inFront.value) stops.toTakeUp else emptySet()
      val skip = before + live + (stops.toTakeUp - retry) + stops.untilNextFront
      val wanted =
        tape.parts.filter { part ->
          val checksCopy = firstTime || part.id in retry
          part.id !in skip && (!part.ready || (checksCopy && wantsCopy(tape, part)))
        }
      val todo = failures.reachable(wanted)
      val endedMeanwhile = before - live
      stops.takenUp(tape.parts.map { it.id }.filterTo(mutableSetOf()) { it in retry && it !in endedMeanwhile })
      adopt(tape, todo)
    }
  }

  /** [part] is copied whatever it is, on [tape] as it is now, and no copy of its video is held. */
  private suspend fun wantsCopy(
    tape: Tape,
    part: TapePart,
  ): Boolean = tape.parts.copyRule(part) == CopyRule.Always && !copies.holds(part.video)
}
