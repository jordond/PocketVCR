package com.pocketvcr.core.model.tape

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal data class LabelOrigin(
  val part: PartId,
  val from: Duration,
  val turn: PictureTurn = PictureTurn.None,
)

internal fun TapePart.asLabelOrigin(): LabelOrigin =
  LabelOrigin(id, (from ?: Duration.ZERO).inWholeMilliseconds.milliseconds, turn)

/**
 * Holds when the label shows another video than the first, an earlier start of it, or the picture it had
 * before it was turned. A cut of the first video's end alone does not count, and neither does a label with
 * no picture yet.
 */
internal val Tape.labelOutdated: Boolean
  get() = labelOrigin?.let { it != parts.first().asLabelOrigin() } ?: false
