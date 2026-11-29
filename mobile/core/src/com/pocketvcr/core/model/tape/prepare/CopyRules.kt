package com.pocketvcr.core.model.tape.prepare

import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoInfo

internal enum class CopyRule {
  // Every video on a tape of several, and every trimmed video: the copy is what plays.
  Always,

  // The whole video alone on its tape: copied only when it is over 1080p.
  WhenTooLarge,
}

/**
 * Takes [part] as one of these parts, a tape's or the tape it would have.
 */
internal fun List<TapePart>.copyRule(part: TapePart): CopyRule =
  if (size > 1 || part.trimmed) CopyRule.Always else CopyRule.WhenTooLarge

internal fun CopyRule.needsCopy(info: VideoInfo): Boolean = this == CopyRule.Always || info.needsCopy

/**
 * Gives the parts to prepare when a tape that held [before] comes to hold [after], in the order of [after]:
 * every part that is new, and every part that was not always copied and now is. Adding a second video to a
 * tape of one prepares the first, and so does trimming it. A part that is already always copied is not
 * prepared again by a trim, since a trim is never in the copy.
 */
internal fun preparing(
  before: List<TapePart>,
  after: List<TapePart>,
): List<TapePart> {
  val was = before.associate { it.id to before.copyRule(it) }
  return after.filter { part ->
    was[part.id] != CopyRule.Always && (part.id !in was || after.copyRule(part) == CopyRule.Always)
  }
}
