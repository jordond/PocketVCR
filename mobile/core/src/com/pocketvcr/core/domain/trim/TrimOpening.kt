package com.pocketvcr.core.domain.trim

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.trim.TrimOpeningOutcome
import com.pocketvcr.core.model.trim.TrimStep

/**
 * Checks that a video can be trimmed: it is on the tape, ready, not gone, long enough, and has a copy that plays,
 * which is made first when there is none.
 */
internal interface TrimOpening {
  suspend fun open(
    tape: TapeId,
    part: PartId,
    report: (TrimStep) -> Unit,
  ): TrimOpeningOutcome
}
