package com.pocketvcr.core.model.tape

import com.pocketvcr.core.model.tape.video.VideoRef

internal enum class PartReplaceOutcome {
  Replaced,

  // The tape or the part is no longer on the shelf.
  Gone,

  // Another part of the tape holds that video, and a video is on a tape once.
  AlreadyOnTape,
}

/**
 * A part whose video was replaced by [found], with what it was [before], for as long as that can be undone.
 * [trimCleared] says the part had a trim and lost it, since the new video's length differs from the old one's.
 */
internal data class ReplacedVideo(
  val tape: TapeId,
  val before: TapePart,
  val found: VideoRef,
  val trimCleared: Boolean,
)

internal sealed interface ReplaceVideoOutcome {
  data class Replaced(
    val replaced: ReplacedVideo,
  ) : ReplaceVideoOutcome

  data object Unreadable : ReplaceVideoOutcome

  data object AlreadyOnTape : ReplaceVideoOutcome

  data object Gone : ReplaceVideoOutcome
}
