package com.pocketvcr.core.domain.export

import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportInputsOutcome
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.fitted
import com.pocketvcr.core.model.tape.play.PartToPlay
import kotlinx.coroutines.CompletableDeferred
import kotlin.time.Duration

/**
 * Lays every part from its original, or answers [outcome] to [made] when a test sets one.
 */
internal class FakeExportInputs : ExportInputs {
  data class Asked(
    val tape: TapeId?,
    val parts: List<TapePart>,
    val from: ExportFrom,
  )

  val found = mutableListOf<Asked>()
  val madeFor = mutableListOf<Asked>()
  var outcome: ExportInputsOutcome? = null

  /**
   * [found] fits each part to this, as the real one does.
   */
  val measured = mutableMapOf<PartId, Duration>()

  var making = false

  /**
   * When set, [made] waits for it after saying so, as a copy that takes time does.
   */
  var gate: CompletableDeferred<Unit>? = null

  override suspend fun found(
    parts: List<TapePart>,
    from: ExportFrom,
  ): List<PartToPlay> {
    found += Asked(null, parts, from)
    return parts.map { part -> PartToPlay.original(measured[part.id]?.let(part::fitted) ?: part) }
  }

  override suspend fun made(
    tape: TapeId,
    parts: List<TapePart>,
    from: ExportFrom,
    onMaking: (Float) -> Unit,
  ): ExportInputsOutcome {
    madeFor += Asked(tape, parts, from)
    if (making) onMaking(0.5f)
    gate?.await()
    return outcome ?: ExportInputsOutcome.Ready(parts.map(PartToPlay::original))
  }
}
