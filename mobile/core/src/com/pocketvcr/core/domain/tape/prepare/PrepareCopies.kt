package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.HeldCopy
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.prepare.inFlight
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

internal class PrepareCopies(
  private val queue: StateFlow<List<PreparingPart>>,
  private val held: suspend (TapePart) -> HeldCopy?,
  private val start: (TapeId, TapePart, CopyRule, CopyCover) -> RunningBatch?,
  private val stop: (RunningBatch) -> Unit,
  private val toTheQueue: (RunningBatch) -> Unit,
) {
  /**
   * Keeps a second copy of a part from being started.
   */
  val making = MutableStateFlow(emptySet<PartId>())

  private val copying = MutableStateFlow(emptyMap<PartId, RunningBatch>())

  suspend fun copyFor(
    tape: TapeId,
    part: TapePart,
    cover: CopyCover,
    progress: (PrepareProgress) -> Unit,
  ): CopyOutcome {
    var told = false
    while (true) {
      held(part)?.let { return it.prepared() }
      if (!told) {
        told = true
        progress(PrepareProgress.Waiting)
      }
      when (val queued = joinQueued(part.id, progress)) {
        PrepareProgress.Ready -> continue
        is PrepareProgress.Failed -> return CopyOutcome.Failed(queued.reason)
        PrepareProgress.Stopped -> if (cover == CopyCover.Queue) return CopyOutcome.Failed(MediaError.Interrupted)
        else -> Unit
      }
      copying.value[part.id]?.let { joined -> await(joined, part, cover, progress)?.let { return it } }
      var mine = false
      making.update {
        mine = part.id !in it
        if (mine) it + part.id else it
      }
      if (!mine) {
        making.first { part.id !in it }
        continue
      }
      val batch = start(tape, part, CopyRule.Always, cover)
      if (batch == null) {
        making.update { it - part.id }
        return CopyOutcome.Failed(MediaError.Interrupted)
      }
      copying.update { it + (part.id to batch) }
      batch.outcome.invokeOnCompletion { forget(part.id, batch) }
      await(batch, part, cover, progress)?.let { return it }
    }
  }

  private fun HeldCopy.prepared() = CopyOutcome.Prepared(file, size, length)

  /**
   * Null when the batch was stopped by its last asker before this one could join it, or was stopped under the queue's
   * cover when the asker holds its own.
   */
  private suspend fun await(
    batch: RunningBatch,
    part: TapePart,
    cover: CopyCover,
    progress: (PrepareProgress) -> Unit,
  ): CopyOutcome? {
    if (!batch.listen(progress, cover)) {
      forget(part.id, batch)
      return null
    }
    try {
      return when (val outcome = batch.outcome.await()) {
        is BatchOutcome.Failed -> {
          val stoppedForOthers =
            outcome.reason == MediaError.Interrupted && cover == CopyCover.Askers && batch.cover == CopyCover.Queue
          if (stoppedForOthers) null else CopyOutcome.Failed(outcome.reason)
        }
        BatchOutcome.Made -> {
          held(part)?.prepared() ?: CopyOutcome.Failed(MediaError.Unreadable)
        }
      }
    } finally {
      when (batch.unlisten(progress)) {
        UnlistenOutcome.Nobody -> {
          forget(part.id, batch)
          stop(batch)
        }
        UnlistenOutcome.ToTheQueue -> {
          toTheQueue(batch)
        }
        UnlistenOutcome.Others -> {}
      }
    }
  }

  private fun forget(
    part: PartId,
    batch: RunningBatch,
  ) = copying.update { all -> if (all[part] === batch) all - part else all }

  // Null when the queue is not making [part] or let it go.
  private suspend fun joinQueued(
    part: PartId,
    progress: (PrepareProgress) -> Unit,
  ): PrepareProgress? {
    if (queue.value
        .firstOrNull { it.part == part }
        ?.progress
        ?.inFlight != true
    ) {
      return null
    }
    return queue
      .map { all -> all.firstOrNull { it.part == part }?.progress }
      .onEach { it?.let(progress) }
      .first { it == null || !it.inFlight }
  }
}
