package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef

internal sealed interface BrowsedPlan {
  data object Nothing : BrowsedPlan

  /**
   * Makes the one video into a tape as it is from a cell.
   */
  data class One(
    val video: VideoRef,
  ) : BrowsedPlan

  data class Add(
    val videos: List<VideoRef>,
  ) : BrowsedPlan

  data object ShelfFull : BrowsedPlan

  /**
   * Names the rest in the dialog. What fitted goes on when it closes.
   */
  data class Over(
    val dialog: OverLimit,
  ) : BrowsedPlan
}

/**
 * Puts [brought] after [picks] on one tape, in the order the system gave. A video already picked, or
 * among the [held] of the tape added [onto], is not added twice, and the ones past [limits] are left off.
 */
internal fun browsedPlan(
  brought: List<VideoRef>,
  picks: List<VideoRef>,
  held: Set<VideoKey>,
  onto: Boolean,
  limits: PickLimits,
  key: (VideoRef) -> VideoKey,
): BrowsedPlan {
  if (brought.size == 1 && picks.isEmpty() && !onto) return BrowsedPlan.One(brought.single())
  val keys = held.toMutableSet()
  picks.forEach { keys.add(key(it)) }
  val fresh = brought.filter { keys.add(key(it)) }
  if (fresh.isEmpty()) return BrowsedPlan.Nothing
  val wanted = picks + fresh
  val unpicked = limits.copy(picked = 0)
  val fits = wanted.take(unpicked.room)
  val over = wanted.drop(fits.size)
  if (over.isEmpty()) return BrowsedPlan.Add(fits)
  if (fits.isEmpty() && unpicked.shelfFull) return BrowsedPlan.ShelfFull
  val proceed = if (fits.isEmpty()) OverLimitProceed.Nothing else OverLimitProceed.Add(fits)
  return BrowsedPlan.Over(leftOffDialog(unpicked, fits.size, over, proceed))
}

internal fun leftOffDialog(
  limits: PickLimits,
  fit: Int,
  leftOff: List<VideoRef>,
  proceed: OverLimitProceed,
  endsTaping: Boolean = false,
) = OverLimit(limits.bound, limits.limit, fit, leftOff, proceed, endsTaping)
