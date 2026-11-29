package com.pocketvcr.core.model.tape

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration

internal fun Tape.playable(missing: Set<PartId>): List<TapePart> = parts.filter { it.ready && it.id !in missing }

/**
 * Adds no time for the joins.
 */
internal fun List<TapePart>.runtime(): Duration = fold(Duration.ZERO) { total, part -> total + part.length }

internal fun List<TapePart>.marks(): List<Duration> {
  var start = Duration.ZERO
  return map { part -> start.also { start += part.length } }
}

/**
 * Holds the only video on this tape, which is what makes a video "on the shelf".
 */
internal val Tape.soleVideo: VideoRef? get() = parts.singleOrNull()?.video
