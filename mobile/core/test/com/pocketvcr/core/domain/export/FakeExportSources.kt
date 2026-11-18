package com.pocketvcr.core.domain.export

import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.fitted
import kotlinx.coroutines.CompletableDeferred
import kotlin.time.Duration

/** Lays every part from its original, or answers [outcome] to [made] when a test sets one. */
class FakeExportSources : ExportSources {
  data class Asked(
    val tape: TapeId?,
    val parts: List<TapePart>,
    val source: PartSource,
  )

  val found = mutableListOf<Asked>()
  val madeFor = mutableListOf<Asked>()
  var outcome: ExportSourcesOutcome? = null

  /** What each video measures now, by its part, which [found] fits the part to as the real one does. */
  val measured = mutableMapOf<PartId, Duration>()

  /** Whether [made] says it is making a copy. */
  var making = false

  /** When set, [made] waits for it after saying so, as a copy that takes time does. */
  var gate: CompletableDeferred<Unit>? = null

  override suspend fun found(
    parts: List<TapePart>,
    source: PartSource,
  ): List<PartToPlay> {
    found += Asked(null, parts, source)
    return parts.map { part -> PartToPlay.original(measured[part.id]?.let(part::fitted) ?: part) }
  }

  override suspend fun made(
    tape: TapeId,
    parts: List<TapePart>,
    source: PartSource,
    onMaking: (Float) -> Unit,
  ): ExportSourcesOutcome {
    madeFor += Asked(tape, parts, source)
    if (making) onMaking(0.5f)
    gate?.await()
    return outcome ?: ExportSourcesOutcome.Ready(parts.map(PartToPlay::original))
  }
}
