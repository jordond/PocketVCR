package com.pocketvcr.ui.trim

import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.TrimOutcome
import com.pocketvcr.core.model.tape.withTrim
import kotlin.time.Duration

/**
 * Holds [part] as it is stored once a draft is kept, and which of its ends the draft moved.
 */
internal data class KeptTrim(
  val part: TapePart,
  val startMoved: Boolean,
  val endMoved: Boolean,
)

/**
 * Trims [part] to this draft. An end left at the video's own is stored as none, so a whole video is stored untrimmed.
 * Gives null when the part cannot be trimmed so: the video, or the part, is shorter than the shortest part.
 */
internal fun TrimDraft.keptOn(part: TapePart): KeptTrim? {
  val trimmed = part.withTrim(from.takeIf { it > Duration.ZERO }, to.takeIf { it < length })
  if (trimmed !is TrimOutcome.Trimmed) return null
  return KeptTrim(
    part = trimmed.part,
    startMoved = trimmed.part.from != part.from,
    endMoved = trimmed.part.to != part.to,
  )
}
