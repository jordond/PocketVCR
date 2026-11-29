package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.tape.TapeId

/**
 * [tape] is null while the add is making the tape.
 */
internal class PendingAdd(
  val tape: TapeId?,
)
