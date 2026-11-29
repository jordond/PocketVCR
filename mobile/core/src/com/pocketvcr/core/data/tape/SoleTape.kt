package com.pocketvcr.core.data.tape

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.soleVideo
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.video.VideoIdentity
import com.pocketvcr.core.platform.video.matchKey

/**
 * Gives the tape [video] is the only video on, or null. When it is the only one on several tapes,
 * gives the first of [shelf], the newest, so the grid and adding a tape agree on which one plays. A
 * kept copy is one pick's own and is on no other tape.
 */
internal fun VideoIdentity.soleTapeOf(
  video: VideoRef,
  shelf: List<Tape>,
): Tape? {
  val key = matchKey(video) ?: return null
  return shelf.firstOrNull { tape -> tape.soleVideo?.let { matchKey(it) } == key }
}

internal fun VideoIdentity.soleTapes(shelf: List<Tape>): Map<VideoKey, Tape> =
  buildMap {
    shelf.forEach { tape -> tape.soleVideo?.let { matchKey(it) }?.let { if (it !in this) put(it, tape) } }
  }
