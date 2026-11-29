package com.pocketvcr.core.model.tape.prepare

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import kotlin.jvm.JvmInline

@JvmInline
internal value class PrepareBatch(
  val value: Int,
)

@Immutable
internal data class PreparingPart(
  val batch: PrepareBatch,
  val tape: TapeId,
  val part: PartId,
  val progress: PrepareProgress,
)

/**
 * Reports how a batch ended, however it did. [parts] are all of its parts in the order they ran, [ready] and
 * [failed] those that got that far, and the rest were not reached when it stopped, which is every [ending]
 * but [BatchEnding.Finished], an undo included. By the time it is sent the tape has been put right (see
 * `PrepareParts`).
 */
@Immutable
internal data class BatchSummary(
  val batch: PrepareBatch,
  val tape: TapeId,
  val parts: List<PartId>,
  val ready: List<PartId>,
  val failed: Map<PartId, MediaError>,
  val ending: BatchEnding,
)

/**
 * Gives the parts of [tape] that are [unmade]. Such a part does not count as ready and its row does not say
 * it plays, whatever [TapePart.ready] says, since that is left set while a copy is made again.
 */
internal fun List<PreparingPart>.unmadeOn(tape: TapeId): Set<PartId> =
  filter { it.tape == tape && it.progress.unmade }.mapTo(mutableSetOf()) { it.part }
