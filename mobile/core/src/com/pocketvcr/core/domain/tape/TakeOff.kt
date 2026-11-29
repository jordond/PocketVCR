package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId

/**
 * Takes [parts] off [tape] and deletes what the app kept for them. False when one of them is the last on the tape,
 * which stays.
 */
internal suspend fun TapeRepository.takeOff(
  tape: TapeId,
  parts: List<PartId>,
): Boolean {
  var all = true
  parts.forEach { part ->
    val removed = removePart(tape, part)
    if (removed == null) all = false else discardPart(removed)
  }
  return all
}
