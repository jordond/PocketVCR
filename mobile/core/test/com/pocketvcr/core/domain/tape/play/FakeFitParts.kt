package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.fitted
import com.pocketvcr.core.model.tape.tape
import kotlin.time.Duration

internal class FakeFitParts(
  var outcome: (Tape) -> Map<PartId, Duration> = { emptyMap() },
) : FitParts {
  val fitted = mutableListOf<Tape>()

  override suspend fun invoke(
    tape: Tape,
    missing: Set<PartId>,
  ): Map<PartId, Duration> {
    fitted += tape
    return outcome(tape)
  }
}
