package com.pocketvcr.core.domain.tape

import kotlin.time.Duration

class FakeFitParts(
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
