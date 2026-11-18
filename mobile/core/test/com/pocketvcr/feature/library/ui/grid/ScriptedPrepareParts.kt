package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.domain.tape.CopyCover
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareBatch
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PrepareResult
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.takeOff
import com.pocketvcr.core.platform.media.HeldCopy
import com.pocketvcr.core.platform.media.MediaError
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * Queues what the real queue does for an add: the new parts, and the parts the tape held, which
 * the queue also makes ready when they have no copy yet. A test says how they went with [progress]
 * and [finish]. [cancel] ends a batch as cancelled, as the real queue does. When every video an
 * add put on the tape failed, [finish] and [stop] take them off as the real queue does, and a tape
 * the add made goes, with its entries.
 */
internal class ScriptedPrepareParts(
  private val repository: TapeRepository,
) : PrepareParts {
  val current = MutableStateFlow(emptyList<PreparingPart>())
  override val parts: StateFlow<List<PreparingPart>> = current

  private val finished = MutableSharedFlow<PrepareResult>(replay = Replay, extraBufferCapacity = Replay)
  override val results: SharedFlow<PrepareResult> = finished

  /** False when nothing needs making ready, as when every copy is held. */
  var queues = true

  /** Whether the parts the tape held are queued too, as they are when they have no copy yet. */
  var queuesHeld = true
  val added = mutableListOf<TapeId?>()

  /** When set, an add waits for it before it commits, which is how a test acts while the add is being made. */
  var hold: kotlinx.coroutines.CompletableDeferred<Unit>? = null
  val cancelled = mutableListOf<PrepareBatch>()

  /** The latest batch, and the tape it is for. */
  var batch: PrepareBatch? = null
  val tapes = mutableMapOf<PrepareBatch, TapeId>()
  val tape: TapeId? get() = batch?.let(tapes::get)
  private var batches = 0

  /** The parts each batch put on its tape. */
  private val addedBy = mutableMapOf<PrepareBatch, Set<PartId>>()

  /** The batches that made their tape. */
  private val madeTape = mutableSetOf<PrepareBatch>()

  override suspend fun add(
    tape: TapeId?,
    commit: suspend () -> TapeId,
  ): PrepareBatch? {
    added += tape
    val held =
      tape
        ?.let { repository.tape(it).first() }
        ?.parts
        ?.map { it.id }
        .orEmpty()
        .toSet()
    hold?.await()
    val made = commit()
    if (!queues) return null
    val queued =
      repository
        .tape(made)
        .first()
        ?.parts
        .orEmpty()
        .filter { it.id !in held || queuesHeld }
    if (queued.isEmpty()) return null
    val next = PrepareBatch(++batches)
    batch = next
    tapes[next] = made
    addedBy[next] =
      repository
        .tape(made)
        .first()
        ?.parts
        .orEmpty()
        .map { it.id }
        .filterTo(mutableSetOf()) { it !in held }
    if (tape == null) madeTape += next
    current.value += queued.map { PreparingPart(next, made, it.id, PrepareProgress.Waiting) }
    return next
  }

  fun progress(
    part: PartId,
    progress: PrepareProgress,
  ) {
    current.value = current.value.map { if (it.part == part) it.copy(progress = progress) else it }
  }

  /** The parts of [of], which is the latest batch. */
  fun partsOf(of: PrepareBatch? = batch): List<PartId> = current.value.filter { it.batch == of }.map { it.part }

  /** Ends [of], the latest batch, with [ready] parts ready and [failed] failed. */
  suspend fun finish(
    of: PrepareBatch? = batch,
    ready: List<PartId> = partsOf(of),
    failed: List<PartId> = emptyList(),
  ) {
    val next = of ?: return
    val all = partsOf(next)
    current.value =
      current.value.filter { it.batch != next || it.part in failed }.map {
        if (it.batch == next) it.copy(progress = PrepareProgress.Failed(MediaError.Unreadable)) else it
      }
    takeOffIfNoneLeft(next, failed)
    finished.tryEmit(
      PrepareResult(
        next,
        tapes[next] ?: return,
        all,
        ready - failed.toSet(),
        failed.associateWith {
          MediaError.Unreadable
        },
        cancelled = false,
      ),
    )
  }

  override suspend fun copyFor(
    tape: TapeId,
    part: TapePart,
    cover: CopyCover,
    progress: (PrepareProgress) -> Unit,
  ): CopyOutcome = CopyOutcome.Failed(MediaError.Interrupted)

  override suspend fun held(part: TapePart): HeldCopy? = null

  /** Ends [of] as the system stopping it, which is cancelled and which no one asked for, after [failed] had failed. */
  suspend fun stop(
    of: PrepareBatch? = batch,
    failed: List<PartId> = emptyList(),
  ) {
    val next = of ?: return
    val all = partsOf(next)
    current.value = current.value.filter { it.batch != next }
    takeOffIfNoneLeft(next, failed)
    val failures = failed.associateWith { MediaError.Unreadable }
    finished.tryEmit(PrepareResult(next, tapes[next] ?: return, all, emptyList(), failures, cancelled = true))
  }

  /**
   * When [failed] holds every part [of] put on its tape, takes them off, and takes off a tape the
   * batch made with every entry of it, as the real queue does when none of an add is left.
   */
  private suspend fun takeOffIfNoneLeft(
    of: PrepareBatch,
    failed: List<PartId>,
  ) {
    val added = addedBy[of].orEmpty()
    val tape = tapes[of] ?: return
    if (added.isEmpty() || !failed.containsAll(added)) return
    repository.takeOff(tape, added.toList())
    if (of in madeTape) {
      repository.remove(tape)
      current.value = current.value.filter { it.tape != tape }
    }
  }

  override fun cancel(batch: PrepareBatch) {
    cancelled += batch
    val all = partsOf(batch)
    current.value = current.value.filter { it.batch != batch }
    finished.tryEmit(
      PrepareResult(batch, tapes[batch] ?: return, all, emptyList(), emptyMap(), cancelled = true, undone = true),
    )
  }

  override fun dismiss(part: PartId) = Unit

  override fun retry(part: PartId) = Unit
}

private const val Replay = 4
