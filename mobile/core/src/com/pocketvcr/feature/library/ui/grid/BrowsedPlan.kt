package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.VideoKey

/** What the grid does with the videos the system picker brought. */
internal sealed interface BrowsedPlan {
  /** Every one of them is picked or on the tape already. */
  data object Nothing : BrowsedPlan

  /** One video and nothing beside it, which is made into a tape as it is from a cell. */
  data class One(
    val video: VideoRef,
  ) : BrowsedPlan

  /** They all fit, after the picked ones. */
  data class Add(
    val videos: List<VideoRef>,
  ) : BrowsedPlan

  /** None fits on a guest's shelf, which the gate answers. */
  data object ShelfFull : BrowsedPlan

  /** More than fit: the dialog names the rest, and what fitted goes on when it is closed. */
  data class Over(
    val dialog: OverLimit,
  ) : BrowsedPlan
}

/**
 * [brought] go after [picks] on one tape, in the order the system gives. A video that is picked
 * already, or among the [held] of the tape they are added [onto], is not added twice, and the
 * ones past [limits] are left off.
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
  val proceed = if (fits.isEmpty()) Proceed.Nothing else Proceed.Add(fits)
  return BrowsedPlan.Over(leftOffDialog(unpicked, fits.size, over, proceed))
}

/** The dialog that names [leftOff], for the limit that [limits] says is the nearer. */
internal fun leftOffDialog(
  limits: PickLimits,
  fit: Int,
  leftOff: List<VideoRef>,
  proceed: Proceed,
  endsTaping: Boolean = false,
) = OverLimit(limits.bound, limits.limit, fit, leftOff, proceed, endsTaping)
