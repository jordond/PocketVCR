package com.pocketvcr.core.model.tape

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal data class LabelOrigin(
  val part: PartId,
  val from: Duration,
)

internal fun TapePart.asLabelOrigin(): LabelOrigin =
  LabelOrigin(id, (from ?: Duration.ZERO).inWholeMilliseconds.milliseconds)

/**
 * Holds when the label shows another video than the first, or an earlier start of it. A cut of the first
 * video's end alone does not count, and neither does a label with no picture yet.
 */
internal val Tape.labelOutdated: Boolean
  get() = labelOrigin?.let { it != parts.first().asLabelOrigin() } ?: false
