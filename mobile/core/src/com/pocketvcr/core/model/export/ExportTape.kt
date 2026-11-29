package com.pocketvcr.core.model.export

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape

/**
 * Describes the tape as a copy made now would have it: in its settled frame, and with the videos that are gone.
 */
@Immutable
internal data class ExportTape(
  val tape: Tape,
  val missing: Set<PartId>,
)
