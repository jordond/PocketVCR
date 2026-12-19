package com.pocketvcr.core.domain.tape.prepare

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.prepare.copyRule
import com.pocketvcr.core.model.tape.prepare.inFlight
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.media.copies.TapeCopies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Log = Logger.withTag("PrepareParts")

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

internal class PrepareReconcile(
  private val state: MutableStateFlow<List<PreparingPart>>,
  private val stops: PrepareStops,
  private val pendingAdds: StateFlow<List<PendingAdd>>,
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

  // Does not decide the part is unwanted: a part that left the shelf may come back.
  private fun drop(part: PartId) {
    running.value[part]?.cancel()
    state.update { all -> all.filter { it.part != part }.withoutFinished() }
  }

  // The entry goes first, so a batch that has not come to the part yet passes it over.
  suspend fun abandon(part: PartId) {
    state.update { all -> all.filter { it.part != part }.withoutFinished() }
    running.value[part]?.cancelAndJoin()
  }

  /**
   * Takes the entries of [part] that [which] names out of the queue. An entry is what kept the part from being tried,
   * so a part that had one is the queue's to take up again.
   */
  private fun letGo(
    part: PartId,
    which: (PrepareProgress) -> Boolean,
  ) {
    fun kept(entry: PreparingPart) = entry.part == part && which(entry.progress)
    val had = state.getAndUpdate { all -> all.filterNot(::kept).withoutFinished() }.any(::kept)
    if (had) stops.asked(listOf(part))
  }

  fun dismiss(part: PartId) {
    letGo(part) { true }
    scope.launch { guarded("Trying a part again") { run() } }
  }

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
   * Reads the queue before the shelf, so a batch started in between is not dropped. A failed entry outlives its part,
   * which was taken off, and goes when its tape does. What it queues, it adopts. It leaves alone a tape with an add in
   * flight, a part whose failure is in the queue to be seen, one whose work the system stopped while the app is
   * behind, and one that was stopped and is held while its entry says so. What the user asked for is taken up wherever
   * the app is. The entry of a stop or a failure goes when its part is ready and wants no copy any more, as when its
   * tape was cut down to one whole video or the copy was made for an asker by name. A video that is gone is not
   * queued, since it cannot be prepared. A part queued when this began and no longer queued ended meanwhile: it is not
   * judged by the shelf as it was read, and stays for the pass its ending starts.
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
      if (pendingAdds.value.any { it.tape == null || it.tape == tape.id }) return@forEach
      val live = state.value.mapTo(mutableSetOf()) { it.part }
      val retry = stops.takenUpAnywhere + if (foreground.inFront.value) stops.takenUpInFront else emptySet()
      val skip = before + live + (stops.takenUpInFront - retry) + stops.untilNextFront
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

  private suspend fun wantsCopy(
    tape: Tape,
    part: TapePart,
  ): Boolean = tape.parts.copyRule(part) == CopyRule.Always && !copies.holds(part.video)
}
