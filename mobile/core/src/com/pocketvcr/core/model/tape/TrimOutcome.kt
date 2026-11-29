package com.pocketvcr.core.model.tape

import kotlin.time.Duration

internal sealed interface TrimOutcome {
  data class Trimmed(
    val part: TapePart,
  ) : TrimOutcome

  /**
   * The video is shorter than [TapeLimits.ShortestPart], so there is nothing to cut.
   */
  data object VideoTooShort : TrimOutcome

  data object PartTooShort : TrimOutcome
}

internal fun TapePart.withTrim(
  from: Duration?,
  to: Duration?,
): TrimOutcome {
  if (from == null && to == null) return TrimOutcome.Trimmed(copy(from = null, to = null))
  if (sourceLength < TapeLimits.ShortestPart) return TrimOutcome.VideoTooShort
  val start = from?.let(FrameGrid::snap)?.takeIf { it > Duration.ZERO }
  val end = to?.let(FrameGrid::snap)?.takeIf { sourceLength - it >= FrameGrid.Frame }
  val trimmed = copy(from = start, to = end)
  return if (trimmed.length < TapeLimits.ShortestPart) TrimOutcome.PartTooShort else TrimOutcome.Trimmed(trimmed)
}

/**
 * Fits the part to a video that now measures [probed]. The stored trim is not rewritten, so a video that
 * grows back gets its trim back.
 */
internal fun TapePart.fitted(probed: Duration): TapePart {
  val fitted = copy(sourceLength = probed, to = to?.takeIf { it < probed })
  return if (fitted.length < TapeLimits.ShortestPart) fitted.copy(from = null, to = null) else fitted
}
