package com.pocketvcr.core.domain.tape

/** When a video on a tape is copied. */
enum class CopyRule {
  /** Every video on a tape of several, and every trimmed video: the copy is what plays. */
  Always,

  /** The whole video that is alone on its tape: copied only when it is over 1080p. */
  WhenTooLarge,
}

/** The rule for [part], which is one of these parts, a tape's or the tape it would have. */
fun List<TapePart>.copyRule(part: TapePart): CopyRule =
  if (size > 1 || part.trimmed) CopyRule.Always else CopyRule.WhenTooLarge

/** Whether a video that probed as [info] is copied under this rule. */
fun CopyRule.needsCopy(info: VideoInfo): Boolean = this == CopyRule.Always || info.needsCopy

/** The parts of a tape that are copied whatever their size. */
fun List<TapePart>.alwaysCopied(): List<TapePart> = filter { copyRule(it) == CopyRule.Always }

/**
 * The parts to prepare when a tape that held [before] comes to hold [after]: every part
 * that is new, and every part that was not always copied and now is, in the order of [after].
 * Adding a second video to a tape of one prepares the first, and so does trimming it. A part that
 * is already always copied is not prepared again by a trim, since a trim is never in the copy.
 */
fun preparing(
  before: List<TapePart>,
  after: List<TapePart>,
): List<TapePart> {
  val was = before.associate { it.id to before.copyRule(it) }
  return after.filter { part ->
    was[part.id] != CopyRule.Always && (part.id !in was || after.copyRule(part) == CopyRule.Always)
  }
}

/**
 * Takes [parts] off [tape] and deletes what the app kept for them. False when one of them is the
 * last on the tape, which stays.
 */
suspend fun TapeRepository.takeOff(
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
