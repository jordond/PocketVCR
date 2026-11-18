package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.domain.tape.CopyCover
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.inFlight
import com.pocketvcr.core.platform.media.HeldCopy
import com.pocketvcr.core.platform.media.MediaError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

/**
 * The copies asked for by name rather than found by the queue: one for each part however many ask.
 * A copy already held is given at once, one the queue is making is waited for, one another asker is
 * making is joined, and each asker hears its progress. A copy made here stops when its last asker
 * leaves, and a batch that has been stopped is not joined: a new asker waits for it to end and
 * makes its own. So does an asker with a cover of its own whose joined copy was stopped under the
 * queue's cover, which is not its to be stopped by. A copy made under an asker's cover that others
 * joined comes under the queue's when that asker leaves, so it is never made under none. An asker
 * under the queue's cover that waited on the queue's own making of the part leaves when that is
 * stopped and held, since the stop was the user's or the system's and is not answered with a new
 * copy under a new cover; one with a cover of its own makes its own.
 */
internal class PrepareCopies(
  private val queue: StateFlow<List<PreparingPart>>,
  private val held: suspend (TapePart) -> HeldCopy?,
  private val start: (TapeId, TapePart, CopyRule, CopyCover) -> Batch?,
  private val stop: (Batch) -> Unit,
  private val toTheQueue: (Batch) -> Unit,
) {
  /** The parts a copy is being made for by an asker of this, so no second one is started. */
  val making = MutableStateFlow(emptySet<PartId>())

  private val copying = MutableStateFlow(emptyMap<PartId, Batch>())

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
   * Null when the batch was stopped by its last asker before this one could join it, or was stopped
   * under the queue's cover when the asker holds its own.
   */
  private suspend fun await(
    batch: Batch,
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
        is BatchEnd.Failed -> {
          val stoppedForOthers =
            outcome.reason == MediaError.Interrupted && cover == CopyCover.Askers && batch.cover == CopyCover.Queue
          if (stoppedForOthers) null else CopyOutcome.Failed(outcome.reason)
        }
        BatchEnd.Made -> {
          held(part)?.prepared() ?: CopyOutcome.Failed(MediaError.Unreadable)
        }
      }
    } finally {
      when (batch.unlisten(progress)) {
        Left.Nobody -> {
          forget(part.id, batch)
          stop(batch)
        }
        Left.ToTheQueue -> {
          toTheQueue(batch)
        }
        Left.Others -> {
          Unit
        }
      }
    }
  }

  private fun forget(
    part: PartId,
    batch: Batch,
  ) = copying.update { all -> if (all[part] === batch) all - part else all }

  /** How the queue's own entry for [part] ended, or null when the queue is not making it or let it go. */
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
