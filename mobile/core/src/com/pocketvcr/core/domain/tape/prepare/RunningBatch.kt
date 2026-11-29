package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.prepare.copyRule
import com.pocketvcr.core.model.tape.prepare.inFlight
import com.pocketvcr.core.platform.sync.ThreadLock
import kotlinx.coroutines.CompletableDeferred

internal class RunningBatch(
  val id: PrepareBatch,
  val tape: TapeId,
  val intent: BatchIntent,
  val createdTape: Boolean,
  val before: List<TapePart>,
  val after: List<TapePart>,
  val todo: List<TapePart>,
  val ruleOverride: CopyRule? = null,
  cover: CopyCover = CopyCover.Queue,
) {
  val added: Set<PartId> =
    if (intent == BatchIntent.Add) after.map { it.id }.toSet() - before.map { it.id }.toSet() else emptySet()

  /**
   * Video that supplied the date, frame and label picture of a tape this batch made.
   */
  var firstVideo: PartId? = after.firstOrNull()?.id

  /**
   * Only a copy asked for by name waits on it.
   */
  val outcome = CompletableDeferred<BatchOutcome>()

  val cameUnderTheQueue = CompletableDeferred<Unit>()

  private val lock = ThreadLock()
  private val askers = mutableListOf<Asker>()
  private var covered = cover
  private var latest: PrepareProgress? = null
  private var closed = false
  private val failures = mutableMapOf<PartId, MediaError>()
  private val readied = mutableSetOf<PartId>()

  /**
   * Keeps the parts that failed, and why, in the batch itself: their queue entries go with a tape that goes, as a tape
   * this batch made does when its last video fails, and the result must still say that they failed.
   */
  val failed: Map<PartId, MediaError>
    get() = lock.withLock { failures.toMap() }

  /**
   * Kept in the batch for the same reason as [failed].
   */
  val ready: List<PartId>
    get() = lock.withLock { todo.map { it.id }.filter { it in readied } }

  fun reached(
    part: PartId,
    progress: PrepareProgress,
  ) {
    lock.withLock {
      if (progress is PrepareProgress.Failed) failures[part] = progress.reason else failures.remove(part)
      if (progress == PrepareProgress.Ready) readied += part else readied -= part
    }
  }

  fun forgave(part: PartId) {
    lock.withLock { failures.remove(part) }
  }

  /**
   * Records the add as reverted for [reason]: that is then why each video it [added] failed, and nothing else failed.
   * Nothing it made ready is left on the tape.
   */
  fun reverted(reason: MediaError) {
    lock.withLock {
      failures.clear()
      readied.clear()
      added.forEach { failures[it] = reason }
    }
  }

  val cover: CopyCover
    get() = lock.withLock { covered }

  val heardLast: PrepareProgress?
    get() = lock.withLock { latest }

  fun heard(progress: PrepareProgress) =
    lock.withLock {
      latest = progress
      askers.toList().forEach { it.listener(progress) }
    }

  /**
   * Adds an asker, told where the batch has got to at once and then each step after, in order. False when the batch
   * was stopped by its last asker leaving: it cannot be joined.
   */
  fun listen(
    listener: (PrepareProgress) -> Unit,
    cover: CopyCover,
  ): Boolean =
    lock.withLock {
      if (closed) return@withLock false
      askers += Asker(listener, cover)
      latest?.let(listener)
      true
    }

  /**
   * Takes an asker away. A batch made under an asker's cover has none once the last asker that holds one has left, so
   * it comes under the queue's for those that still wait on it.
   */
  fun unlisten(listener: (PrepareProgress) -> Unit): UnlistenOutcome =
    lock.withLock {
      askers.firstOrNull { it.listener === listener }?.let { askers -= it }
      when {
        closed -> {
          UnlistenOutcome.Others
        }
        askers.isEmpty() -> {
          closed = true
          UnlistenOutcome.Nobody
        }
        covered == CopyCover.Askers && askers.none { it.cover == CopyCover.Askers } -> {
          covered = CopyCover.Queue
          cameUnderTheQueue.complete(Unit)
          UnlistenOutcome.ToTheQueue
        }
        else -> {
          UnlistenOutcome.Others
        }
      }
    }

  private class Asker(
    val listener: (PrepareProgress) -> Unit,
    val cover: CopyCover,
  )
}

/**
 * Gives the queue once [batch] was stopped. Its failures stay to be seen, and the unfinished parts that are held stay
 * as [PrepareProgress.Stopped], which is what holds them. Held are the ones the stop bound in [parked], which after the
 * cover's Cancel is all of them, and, when the batch was [undone], each part left on the tape that still wants making:
 * one the batch added came off, and one that was ready and needed a copy only for the tape the add would have made
 * needs none on the tape as it was.
 */
internal fun List<PreparingPart>.afterStopOf(
  batch: RunningBatch,
  undone: Boolean,
  parked: Set<PartId>,
): List<PreparingPart> {
  val held =
    parked +
      batch.todo
        .filter { undone && it.id !in batch.added && (!it.ready || batch.before.copyRule(it) == CopyRule.Always) }
        .map { it.id }
  return mapNotNull { entry ->
    when {
      entry.batch != batch.id || entry.progress is PrepareProgress.Failed -> entry
      entry.progress.inFlight && entry.part in held -> entry.copy(progress = PrepareProgress.Stopped)
      else -> null
    }
  }
}
