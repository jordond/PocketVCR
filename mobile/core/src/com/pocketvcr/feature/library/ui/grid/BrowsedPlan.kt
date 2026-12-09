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
}

/**
 * Puts [brought] after [picks] on one tape, in the order the system gave. A video already picked, or
 * among the [held] of the tape added [onto], is not added twice.
 */
internal fun browsedPlan(
  brought: List<VideoRef>,
  picks: List<VideoRef>,
  held: Set<VideoKey>,
  onto: Boolean,
  key: (VideoRef) -> VideoKey,
): BrowsedPlan {
  if (brought.size == 1 && picks.isEmpty() && !onto) return BrowsedPlan.One(brought.single())
  val keys = held.toMutableSet()
  picks.forEach { keys.add(key(it)) }
  val fresh = brought.filter { keys.add(key(it)) }
  if (fresh.isEmpty()) return BrowsedPlan.Nothing
  return BrowsedPlan.Add(picks + fresh)
}
