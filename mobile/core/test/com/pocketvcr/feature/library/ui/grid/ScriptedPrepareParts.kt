package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.domain.tape.takeOff
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.BatchEnding
import com.pocketvcr.core.model.tape.prepare.BatchSummary
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.HeldCopy
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * Queues what the real queue does for an add, including the held parts that have no copy yet. When
 * every video an add put on the tape failed, [finish] and [stop] take them off as the real queue
 * does, and a tape the add made goes, with its entries.
 */
internal class ScriptedPrepareParts(
  private val repository: TapeRepository,
) : PrepareParts {
  val current = MutableStateFlow(emptyList<PreparingPart>())
  override val parts: StateFlow<List<PreparingPart>> = current

  private val finished = MutableSharedFlow<BatchSummary>(replay = Replay, extraBufferCapacity = Replay)
  override val results: SharedFlow<BatchSummary> = finished

  var queues = true

  var queuesHeld = true
  val added = mutableListOf<TapeId?>()

  /**
   * Makes an add wait for it before it commits, so a test can act while the add is being made.
   */
  var hold: kotlinx.coroutines.CompletableDeferred<Unit>? = null
  val cancelled = mutableListOf<PrepareBatch>()

  var batch: PrepareBatch? = null
  val tapes = mutableMapOf<PrepareBatch, TapeId>()
  val tape: TapeId? get() = batch?.let(tapes::get)
  private var batches = 0

  private val addedBy = mutableMapOf<PrepareBatch, Set<PartId>>()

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

  fun partsOf(of: PrepareBatch? = batch): List<PartId> = current.value.filter { it.batch == of }.map { it.part }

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
      BatchSummary(
        next,
        tapes[next] ?: return,
        all,
        ready - failed.toSet(),
        failed.associateWith {
          MediaError.Unreadable
        },
        ending = BatchEnding.Finished,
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

  /**
   * Stops a batch as the system does: cancelled, and no one asked for it.
   */
  suspend fun stop(
    of: PrepareBatch? = batch,
    failed: List<PartId> = emptyList(),
  ) {
    val next = of ?: return
    val all = partsOf(next)
    current.value = current.value.filter { it.batch != next }
    takeOffIfNoneLeft(next, failed)
    val failures = failed.associateWith { MediaError.Unreadable }
    finished.tryEmit(
      BatchSummary(next, tapes[next] ?: return, all, emptyList(), failures, ending = BatchEnding.Stopped),
    )
  }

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
      BatchSummary(batch, tapes[batch] ?: return, all, emptyList(), emptyMap(), ending = BatchEnding.Undone),
    )
  }

  override fun dismiss(part: PartId) = Unit

  override fun retry(part: PartId) = Unit

  override suspend fun abandon(part: PartId) = Unit
}

private const val Replay = 4
