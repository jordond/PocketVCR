package com.pocketvcr.core.model.tape

internal data class RemovedPart(
  val tape: TapeId,
  val part: TapePart,
  val position: Int,
)

internal data class RemovedTape(
  val tape: Tape,
)

internal enum class PartRestoreOutcome {
  Restored,

  TapeGone,

  // The tape holds that video again, and a video is on a tape once.
  AlreadyOnTape,
}
