package com.pocketvcr.feature.library.domain

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.AddPicked
import com.pocketvcr.core.domain.tape.AddPickedOutcome
import com.pocketvcr.core.domain.tape.AddUndo
import com.pocketvcr.core.domain.tape.PickedTaping
import com.pocketvcr.core.domain.tape.PrepareBatch
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareResult
import com.pocketvcr.core.domain.tape.ShelfNotice
import com.pocketvcr.core.domain.tape.ShelfNotices
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapingEnd
import com.pocketvcr.core.domain.tape.TapingProgress
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.ktx.nullOnFailure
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

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultPickedTaping(
  private val addPicked: AddPicked,
  private val prepare: PrepareParts,
  private val notices: ShelfNotices,
  /** The app's scope, which a commit runs in so that leaving the grid cannot cut it between two writes. */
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
  ): TapingEnd {
    val run = Run().also { current = it }
    val committing =
      scope.async {
        nullOnFailure(Log, "Adding the picked videos failed") { addPicked(videos, onto) }
          ?: AddPickedOutcome.NothingAdded
      }
    val added = committing.await()
    if (added is AddPickedOutcome.Started && added.added.isNotEmpty()) {
      counter.added(added.tape, added.added, created = onto == null)
    }
    return try {
      when (added) {
        AddPickedOutcome.NothingAdded -> TapingEnd.AllFailed
        AddPickedOutcome.ShelfFull -> TapingEnd.ShelfFull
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
   * A new tape whose every copy fails after the card was taken away is removed with nobody
   * watching, so the shelf is left the word. It waits in the app's scope, as the grid may be gone.
   */
  private fun tellWhenLost(
    batch: PrepareBatch,
    added: AddPickedOutcome.Started,
  ) {
    if (added.held > 0) return
    scope.launch {
      val result = prepare.results.first { it.batch == batch }
      if (ending(result, added) == TapingEnd.AllFailed) {
        notices.post(ShelfNotice.NoneCouldBePlayed)
      }
    }
  }

  /** In the app's scope, so that leaving the grid cannot cut it, and a failure is logged and not thrown. */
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
  ): TapingEnd {
    val batch = added.batch
    // A cancel that came while the add was being committed puts the tape back as it was.
    val undo = added.undo
    if (run.cancelRequested && (batch != null || undo != null)) {
      if (batch != null) {
        prepare.cancel(batch)
        return ending(prepare.results.first { it.batch == batch }, added)
      }
      if (undo != null) undoInScope(undo)
      return TapingEnd.Cancelled
    }
    if (added.total == 0) {
      return when {
        added.shelfFull.isNotEmpty() -> TapingEnd.ShelfFull
        added.leftOff.isNotEmpty() -> TapingEnd.LeftOff(added)
        run.released -> TapingEnd.Released
        added.unreadable > 0 -> TapingEnd.AllFailed
        else -> TapingEnd.Taped(added.tape)
      }
    }
    // The names are known now, so they are shown now, also when the card was taken away meanwhile.
    if (added.leftOff.isNotEmpty()) onLeftOff(added)
    if (run.released) {
      batch?.let { tellWhenLost(it, added) }
      return TapingEnd.Released
    }
    if (batch == null) return TapingEnd.Taped(added.tape)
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
    if (run.released) return TapingEnd.Released
    return ending(result, added)
  }

  /**
   * A video the tape already had that failed does not end the add for the others: it was gone or
   * out of reach and is left as it is, and one that reverted the add took every added video off,
   * which the count of those says. It was cancelled only when the queue says the add was undone: a
   * Cancel on the card that came after the batch had been stopped left the videos on the tape.
   * An add none of whose videos is left has nothing a stop could have kept, so a stop that fell as
   * the last one failed is not told as one: no tape is shelved for it, and it is said that none
   * could be played.
   */
  private fun ending(
    result: PrepareResult,
    added: AddPickedOutcome.Started,
  ): TapingEnd {
    val own = result.failed.keys.count { it in added.added }
    return when {
      result.undone -> TapingEnd.Cancelled
      added.total - own <= 0 -> TapingEnd.AllFailed
      result.cancelled -> TapingEnd.Stopped(added.tape)
      else -> TapingEnd.Taped(added.tape)
    }
  }
}
