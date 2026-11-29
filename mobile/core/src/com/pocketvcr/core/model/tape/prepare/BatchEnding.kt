package com.pocketvcr.core.model.tape.prepare

/**
 * A stop by the cover or the system leaves the batch's videos on the tape. An undo is the stop
 * `PrepareParts.cancel` makes, which for an add puts the tape back as it was.
 */
internal enum class BatchEnding {
  Finished,
  Stopped,
  Undone,
}
