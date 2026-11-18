package com.pocketvcr.core.domain.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.media.HeldCopy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.seconds

/** Replays [script] for a part, or readies it when it has none, or throws what is in [throws]. */
class FakePrepareVideo : PrepareVideo {
  data class Request(
    val tape: TapeId,
    val part: TapePart,
    val rule: CopyRule,
  )

  val requests = mutableListOf<Request>()
  val script = mutableMapOf<PartId, List<PrepareProgress>>()
  val throws = mutableMapOf<PartId, Throwable>()
  val covers = mutableListOf<BackgroundCover?>()

  /** Runs when a part has been prepared, so a test can store the copy the real one would have made. */
  var onPrepared: (TapePart) -> Unit = {}

  override fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover?,
  ): Flow<PrepareProgress> =
    flow {
      covers += cover
      requests += Request(tape, part, rule)
      throws[part.id]?.let { throw it }
      emitAll((script[part.id] ?: listOf(PrepareProgress.Ready)).asFlow())
      onPrepared(part)
    }
}

/** Records what is started and cancelled, and lets a test set [parts] by hand. */
class FakePrepareParts : PrepareParts {
  val current = MutableStateFlow(emptyList<PreparingPart>())
  override val parts: StateFlow<List<PreparingPart>> = current

  val added = mutableListOf<TapeId?>()

  /** The parts [copyFor] was asked about, in order. */
  val copied = mutableListOf<TapePart>()
  var copyResult: CopyOutcome = CopyOutcome.Prepared(VideoRef.File("copy.mp4"), IntSize(1280, 720), 10.seconds)

  /** The copy already held for a part, which is given without making one, as the real queue does. */
  var holding: suspend (TapePart) -> HeldCopy? = { null }

  /** The cover each copy was asked for under, in order. */
  val covers = mutableListOf<CopyCover>()

  /** The steps [copyFor] reports after Waiting, as the queue or a copy it joins would. */
  var steps: (TapePart) -> List<PrepareProgress> = { emptyList() }

  /** Held until a test completes it, so that a copy stays in the middle of its making. */
  var copyGate: CompletableDeferred<Unit>? = null

  /** Runs when a copy is asked for, so a test can store the copy the real queue would have made. */
  var onCopy: suspend (TapePart) -> Unit = {}
  val cancelled = mutableListOf<PrepareBatch>()
  val dismissed = mutableListOf<PartId>()
  val retried = mutableListOf<PartId>()
  override val results: SharedFlow<PrepareResult> = MutableSharedFlow()

  override suspend fun add(
    tape: TapeId?,
    commit: suspend () -> TapeId,
  ): PrepareBatch? {
    added += tape
    commit()
    return PrepareBatch(added.size)
  }

  override suspend fun copyFor(
    tape: TapeId,
    part: TapePart,
    cover: CopyCover,
    progress: (PrepareProgress) -> Unit,
  ): CopyOutcome {
    covers += cover
    holding(part)?.let { return CopyOutcome.Prepared(it.file, it.size, it.length) }
    progress(PrepareProgress.Waiting)
    steps(part).forEach(progress)
    copyGate?.await()
    copied += part
    onCopy(part)
    return copyResult
  }

  override suspend fun held(part: TapePart): HeldCopy? = holding(part)

  override fun cancel(batch: PrepareBatch) {
    cancelled += batch
  }

  override fun dismiss(part: PartId) {
    dismissed += part
    current.update { all -> all.filter { it.part != part } }
  }

  override fun retry(part: PartId) {
    retried += part
    current.update { all -> all.filter { it.part != part } }
  }
}
