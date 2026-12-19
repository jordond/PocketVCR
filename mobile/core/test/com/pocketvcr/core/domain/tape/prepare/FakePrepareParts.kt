package com.pocketvcr.core.domain.tape.prepare

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.BatchSummary
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.HeldCopy
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.seconds

internal class FakePrepareParts : PrepareParts {
  val current = MutableStateFlow(emptyList<PreparingPart>())
  override val parts: StateFlow<List<PreparingPart>> = current

  val added = mutableListOf<TapeId?>()

  val copied = mutableListOf<TapePart>()
  var copyResult: CopyOutcome = CopyOutcome.Prepared(VideoRef.File("copy.mp4"), IntSize(1280, 720), 10.seconds)

  /**
   * Given without making one, as the real queue does.
   */
  var holding: suspend (TapePart) -> HeldCopy? = { null }

  val covers = mutableListOf<CopyCover>()

  /**
   * Reported after Waiting, as the queue or a copy it joins would.
   */
  var steps: (TapePart) -> List<PrepareProgress> = { emptyList() }

  /**
   * Keeps a copy in the middle of its making until a test completes it.
   */
  var copyGate: CompletableDeferred<Unit>? = null

  /**
   * Lets a test store the copy the real queue would have made.
   */
  var onCopy: suspend (TapePart) -> Unit = {}
  val cancelled = mutableListOf<PrepareBatch>()
  val dismissed = mutableListOf<PartId>()
  val retried = mutableListOf<PartId>()
  override val results: SharedFlow<BatchSummary> = MutableSharedFlow()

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

  val abandoned = mutableListOf<PartId>()

  override suspend fun abandon(part: PartId) {
    abandoned += part
    current.update { all -> all.filter { it.part != part } }
  }

  override fun retry(part: PartId) {
    retried += part
    current.update { all -> all.filter { it.part != part } }
  }
}
