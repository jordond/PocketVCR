package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.domain.tape.CopyCover
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareBatch
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.copyRule
import com.pocketvcr.core.domain.tape.inFlight
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.sync.Lock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal const val ResultBuffer = 16
internal const val ResultReplay = 4

internal enum class Intent {
  /** A live add: its new parts may come off, and a tape it made may go, when one fails or the add is undone. */
  Add,

  /** Work the queue found: nothing is ever taken off. */
  Adopt,

  /** A copy of one video made for an asker of `copyFor` that waits for it by name. */
  Copy,
}

/** How a batch ended, as an asker that waited for it is told. */
internal sealed interface BatchEnd {
  data object Made : BatchEnd

  data class Failed(
    val reason: MediaError,
  ) : BatchEnd
}

/** What an asker leaving a batch leaves behind it. */
internal enum class Left {
  /** Others still wait on it under the cover it has. */
  Others,

  /** The asker whose cover it was made under was the last of those, so it goes on under the queue's. */
  ToTheQueue,

  /** Nobody waits on it any more, which closes it. */
  Nobody,
}

internal class Batch(
  val id: PrepareBatch,
  val tape: TapeId,
  val intent: Intent,
  val createdTape: Boolean,
  val before: List<TapePart>,
  val after: List<TapePart>,
  val todo: List<TapePart>,
  /** What [after] would say, when the batch has one to give instead. */
  val rule: CopyRule? = null,
  cover: CopyCover = CopyCover.Queue,
) {
  val added: Set<PartId> =
    if (intent == Intent.Add) after.map { it.id }.toSet() - before.map { it.id }.toSet() else emptySet()

  /** The video the date, the frame and the label picture of a tape this batch made came from. */
  var firstVideo: PartId? = after.firstOrNull()?.id

  /** Only a copy asked for by name waits on it. */
  val outcome = CompletableDeferred<BatchEnd>()

  /** Completed when a batch made under an asker's cover comes under the queue's. */
  val cameUnderTheQueue = CompletableDeferred<Unit>()

  private val lock = Lock()
  private val askers = mutableListOf<Asker>()
  private var covered = cover
  private var latest: PrepareProgress? = null
  private var closed = false
  private val failures = mutableMapOf<PartId, MediaError>()
  private val readied = mutableSetOf<PartId>()

  /**
   * The parts that failed, and why. The batch keeps them itself, since their entries in the queue
   * go with a tape that goes, as a tape this batch made does when its last video fails, and the
   * result must still say that they failed.
   */
  val failed: Map<PartId, MediaError>
    get() = lock.withLock { failures.toMap() }

  /** The parts made ready, in the order of [todo], kept by the batch for the same reason as [failed]. */
  val ready: List<PartId>
    get() = lock.withLock { todo.map { it.id }.filter { it in readied } }

  /** Where [part] has got to: it is among the [failed] while that is a failure, and among the [ready] once it is. */
  fun reached(
    part: PartId,
    progress: PrepareProgress,
  ) {
    lock.withLock {
      if (progress is PrepareProgress.Failed) failures[part] = progress.reason else failures.remove(part)
      if (progress == PrepareProgress.Ready) readied += part else readied -= part
    }
  }

  /** [part] is no failure of the batch after all, as one that is left as it was is not. */
  fun forgave(part: PartId) {
    lock.withLock { failures.remove(part) }
  }

  /**
   * The add was reverted for [reason], which is then why each video it [added] failed, and nothing
   * else did. Nothing it made ready is left on the tape.
   */
  fun reverted(reason: MediaError) {
    lock.withLock {
      failures.clear()
      readied.clear()
      added.forEach { failures[it] = reason }
    }
  }

  /** Whose cover it is made under now. */
  val cover: CopyCover
    get() = lock.withLock { covered }

  /** The last step it told. */
  val heardLast: PrepareProgress?
    get() = lock.withLock { latest }

  /** Each step of each part is told to every asker waiting on the batch. */
  fun heard(progress: PrepareProgress) =
    lock.withLock {
      latest = progress
      askers.toList().forEach { it.listener(progress) }
    }

  /**
   * Adds an asker, which is told where the batch has got to at once and then each step after, in
   * order. False when the batch has been stopped by its last asker leaving: it cannot be joined.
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
   * Takes an asker away. A batch made under an asker's cover has none once the last asker that
   * holds one has left, so it comes under the queue's for those that still wait on it.
   */
  fun unlisten(listener: (PrepareProgress) -> Unit): Left =
    lock.withLock {
      askers.firstOrNull { it.listener === listener }?.let { askers -= it }
      when {
        closed -> {
          Left.Others
        }
        askers.isEmpty() -> {
          closed = true
          Left.Nobody
        }
        covered == CopyCover.Askers && askers.none { it.cover == CopyCover.Askers } -> {
          covered = CopyCover.Queue
          cameUnderTheQueue.complete(Unit)
          Left.ToTheQueue
        }
        else -> {
          Left.Others
        }
      }
    }

  private class Asker(
    val listener: (PrepareProgress) -> Unit,
    val cover: CopyCover,
  )
}

/** An add that has not committed yet. [tape] is null while it is making the tape. */
internal class Registered(
  val tape: TapeId?,
)

/**
 * [part] has what it wanted, so the entry that says it was stopped or that its copy failed goes.
 * Nothing is asked for.
 */
internal fun MutableStateFlow<List<PreparingPart>>.settle(part: PartId) {
  fun said(entry: PreparingPart) =
    entry.part == part && (entry.progress == PrepareProgress.Stopped || entry.progress is PrepareProgress.Failed)
  update { all -> all.filterNot(::said).withoutFinished() }
}

/** A batch whose parts are all ready has nothing left to say, so its entries go. */
internal fun List<PreparingPart>.withoutFinished(): List<PreparingPart> {
  val done = groupBy { it.batch }.filterValues { parts -> parts.all { it.progress == PrepareProgress.Ready } }.keys
  return filter { it.batch !in done }
}

/**
 * The queue once [batch] was stopped: its failures stay to be seen, and the parts it had not
 * finished that are held stay as [PrepareProgress.Stopped], which is what holds them. Those are the
 * ones the stop bound [parked], which after the cover's Cancel is every one of them, and
 * when the batch was undone ([undone]) each part the tape is left with that still wants making: one
 * the batch added came off, and one that was ready and needed a copy only for what the add would
 * have made of the tape needs none on the tape as it was.
 */
internal fun List<PreparingPart>.afterStopOf(
  batch: Batch,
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
