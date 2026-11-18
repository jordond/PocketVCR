package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.platform.files.VideoIdentity
import com.pocketvcr.core.platform.files.VideoKey
import com.pocketvcr.core.platform.files.matchKey
import kotlin.time.Duration

/** The parts that play: ready, and not among those whose video is gone. */
fun Tape.playable(missing: Set<PartId>): List<TapePart> = parts.filter { it.ready && it.id !in missing }

/** The tape's playing time: every part from its in point to its out point. The join adds none. */
fun List<TapePart>.runtime(): Duration = fold(Duration.ZERO) { total, part -> total + part.length }

/** The counter reading where each part starts. */
fun List<TapePart>.marks(): List<Duration> {
  var start = Duration.ZERO
  return map { part -> start.also { start += part.length } }
}

/** The video that is the only one on this tape, which is what makes a video "on the shelf". */
val Tape.soleVideo: VideoRef? get() = parts.singleOrNull()?.video

/**
 * The tape [video] is the only video on, or null. A video can be the only one on several tapes
 *, and then it is the first of [shelf], which is the newest, so the grid and adding a tape
 * agree on which one plays. A kept copy is one pick's own and is on no other tape.
 */
fun VideoIdentity.soleTapeOf(
  video: VideoRef,
  shelf: List<Tape>,
): Tape? {
  val key = matchKey(video) ?: return null
  return shelf.firstOrNull { tape -> tape.soleVideo?.let { matchKey(it) } == key }
}

/** The tape each video is the only video on, by [soleTapeOf]'s rule. */
fun VideoIdentity.soleTapes(shelf: List<Tape>): Map<VideoKey, Tape> =
  buildMap {
    shelf.forEach { tape -> tape.soleVideo?.let { matchKey(it) }?.let { if (it !in this) put(it, tape) } }
  }
