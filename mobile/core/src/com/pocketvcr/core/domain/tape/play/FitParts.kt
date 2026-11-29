package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import kotlin.time.Duration

/**
 * Probes the parts of a tape when it loads and says how long each video is now. A part that is [missing], not ready or
 * still in iCloud is not probed, and one that cannot be probed is left out, so it stays as stored. The stored trim is
 * never rewritten.
 */
internal interface FitParts {
  suspend operator fun invoke(
    tape: Tape,
    missing: Set<PartId> = emptySet(),
  ): Map<PartId, Duration>
}
