package com.pocketvcr.core.model.tape

internal data class RemovedPart(
  val tape: TapeId,
  val part: TapePart,
  val position: Int,
  // An Undo may bring the shelf back to this many videos.
  val videosOnShelf: Int,
)

internal data class RemovedTape(
  val tape: Tape,
  // An Undo may bring the shelf back to this many videos.
  val videosOnShelf: Int,
)

internal enum class PartRestoreOutcome {
  Restored,

  TapeGone,

  // The tape holds that video again, and a video is on a tape once.
  AlreadyOnTape,

  TapeFull,

  ShelfFull,
}

internal enum class TapeRestoreOutcome {
  Restored,

  ShelfFull,
}
