package com.pocketvcr.core.model.tape

internal enum class PartReplaceOutcome {
  Replaced,

  // The tape or the part is no longer on the shelf.
  Gone,

  // Another part of the tape holds that video, and a video is on a tape once.
  AlreadyOnTape,
}

internal sealed interface ReplaceVideoOutcome {
  /**
   * [trimCleared] says the part had a trim and lost it, since the new video's length differs from the old one's.
   */
  data class Replaced(
    val trimCleared: Boolean,
  ) : ReplaceVideoOutcome

  data object Unreadable : ReplaceVideoOutcome

  data object AlreadyOnTape : ReplaceVideoOutcome

  data object Gone : ReplaceVideoOutcome
}
