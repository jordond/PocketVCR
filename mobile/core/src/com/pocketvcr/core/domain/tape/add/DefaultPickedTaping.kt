package com.pocketvcr.core.domain.tape.add

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.ShelfNotices
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.prepare.BatchEnding
import com.pocketvcr.core.model.tape.prepare.BatchSummary
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Log = Logger.withTag("PickedTaping")

/**
 * Runs a commit in [scope], the app's, so leaving the grid cannot cut it between two writes.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultPickedTaping(
  private val addPicked: AddPicked,
  private val prepare: PrepareParts,
  private val notices: ShelfNotices,
  private val scope: CoroutineScope,
  private val counter: TapeCounter,
) : PickedTaping {
  private class Run {
    var batch: PrepareBatch? = null
    var added: AddPickedOutcome.Started? = null
    var cancelRequested = false
    var released = false
    var watching: Job? = null
  }

  private var current: Run? = null

  override suspend fun run(
    videos: List<VideoRef>,
    onto: Tape?,
    onProgress: (TapingProgress) -> Unit,
    onLeftOff: (AddPickedOutcome.Started) -> Unit,
    label: NewLabel?,
  ): TapingOutcome {
    val run = Run().also { current = it }
    val committing =
      scope.async {
        nullOnFailure(Log, "Adding the picked videos failed") { addPicked(videos, onto, label) }
          ?: AddPickedOutcome.NothingAdded
      }
    val added = committing.await()
    if (added is AddPickedOutcome.Started && added.added.isNotEmpty()) {
      counter.added(added.tape, added.added, created = onto == null)
    }
    return try {
      when (added) {
        AddPickedOutcome.NothingAdded -> TapingOutcome.AllFailed
        AddPickedOutcome.ShelfFull -> TapingOutcome.ShelfFull
        is AddPickedOutcome.Started -> follow(run, added, onProgress, onLeftOff)
      }
    } finally {
      if (current === run) current = null
    }
  }

  override fun cancel() {
    val run = current ?: return
    run.cancelRequested = true
    run.batch?.let(prepare::cancel)
  }

  override fun release() {
    val run = current ?: return
    run.released = true
    run.watching?.cancel()
    val batch = run.batch
    val added = run.added
    run.batch = null
    current = null
    if (batch != null && added != null) tellWhenLost(batch, added)
  }

  /**
   * Tells the shelf when a new tape whose every copy failed after the card was taken away is removed with nobody
   * watching. Waits in the app's scope, as the grid may be gone.
   */
  private fun tellWhenLost(
    batch: PrepareBatch,
    added: AddPickedOutcome.Started,
  ) {
    if (added.held > 0) return
    scope.launch {
      val result = prepare.results.first { it.batch == batch }
      if (ending(result, added) == TapingOutcome.AllFailed) {
        notices.post(ShelfNotice.NoneCouldBePlayed)
      }
    }
  }

  // In the app's scope, so leaving the grid cannot cut it. A failure is logged and not thrown.
  private suspend fun undoInScope(undo: AddUndo) {
    scope
      .async {
        try {
          undo()
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (failure: Throwable) {
          Log.w(failure) { "Taking back the add failed" }
        }
      }.await()
  }

  private suspend fun follow(
    run: Run,
    added: AddPickedOutcome.Started,
    onProgress: (TapingProgress) -> Unit,
    onLeftOff: (AddPickedOutcome.Started) -> Unit,
  ): TapingOutcome {
    val batch = added.batch
    // A cancel that came while the add was being committed puts the tape back as it was.
    val undo = added.undo
    if (run.cancelRequested && (batch != null || undo != null)) {
      if (batch != null) {
        prepare.cancel(batch)
        return ending(prepare.results.first { it.batch == batch }, added)
      }
      if (undo != null) undoInScope(undo)
      return TapingOutcome.Cancelled
    }
    if (added.total == 0) {
      return when {
        added.shelfFull.isNotEmpty() -> TapingOutcome.ShelfFull
        added.leftOff.isNotEmpty() -> TapingOutcome.LeftOff(added)
        run.released -> TapingOutcome.Released
        added.unreadable > 0 -> TapingOutcome.AllFailed
        else -> TapingOutcome.Taped(added.tape)
      }
    }
    // The names are known now, so they are shown now, also when the card was taken away meanwhile.
    if (added.leftOff.isNotEmpty()) onLeftOff(added)
    if (run.released) {
      batch?.let { tellWhenLost(it, added) }
      return TapingOutcome.Released
    }
    if (batch == null) return TapingOutcome.Taped(added.tape)
    run.batch = batch
    run.added = added
    val result =
      coroutineScope {
        run.watching =
          launch {
            prepare.parts.collect { all ->
              val inBatch = all.filter { it.batch == batch }
              // The tape's own videos are made ready again first, which the bar covers.
              val (mine, others) = inBatch.partition { it.part in added.added }
              onProgress(TapingProgress(added, mine, others))
            }
          }
        prepare.results.first { it.batch == batch }.also { run.watching?.cancel() }
      }
    if (run.released) return TapingOutcome.Released
    return ending(result, added)
  }

  /**
   * Does not end the add for the others on a failed video the tape already had: it was gone or out of reach and is left
   * as it is. One that reverted the add took every added video off, which the count of those says. The add was
   * cancelled only when the queue says it was undone: a Cancel on the card after the batch had been stopped left the
   * videos on the tape. An add with none of its videos left has nothing a stop could have kept, so a stop that fell as
   * the last one failed is not told as one: no tape is shelved for it, and it is said that none could be played.
   */
  private fun ending(
    result: BatchSummary,
    added: AddPickedOutcome.Started,
  ): TapingOutcome {
    val allFailed = added.total - result.failed.keys.count { it in added.added } <= 0
    return when (result.ending) {
      BatchEnding.Undone -> TapingOutcome.Cancelled
      BatchEnding.Stopped -> if (allFailed) TapingOutcome.AllFailed else TapingOutcome.Stopped(added.tape)
      BatchEnding.Finished -> if (allFailed) TapingOutcome.AllFailed else TapingOutcome.Taped(added.tape)
    }
  }
}
