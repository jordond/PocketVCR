package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.core.model.tape.TapeLimits

/**
 * Names the nearest limit, which the bar counts against.
 */
internal enum class PickBound { Tape, Shelf }

/**
 * Lists the notes most pressing first.
 */
internal enum class PickNote { None, Tap, TapeFull, ShelfFull, InCloud }

@Immutable
internal sealed interface PickAction {
  data object None : PickAction

  data class Put(
    val count: Int,
  ) : PickAction

  data class Add(
    val count: Int,
  ) : PickAction

  val enabled: Boolean get() = this !is None
}

/**
 * Holds the tape's [onTape] count and, for a guest, the shelf's [guestShelf] count, null for a member.
 * The tighter limit decides what is counted and left, and a tie goes to the shelf, which is the one a
 * guest can lift.
 */
@Immutable
internal data class PickLimits(
  val onTape: Int,
  val picked: Int,
  val guestShelf: Int?,
) {
  private val tapeLeft: Int get() = TapeLimits.MostVideos - onTape - picked
  private val shelfLeft: Int? get() = guestShelf?.let { GuestLimits.ShelfVideos - it - picked }

  val bound: PickBound
    get() = if (shelfLeft?.let { it <= tapeLeft } == true) PickBound.Shelf else PickBound.Tape

  val count: Int get() = if (bound == PickBound.Shelf) (guestShelf ?: 0) + picked else onTape + picked

  val limit: Int get() = if (bound == PickBound.Shelf) GuestLimits.ShelfVideos else TapeLimits.MostVideos

  val left: Int get() = (if (bound == PickBound.Shelf) shelfLeft ?: 0 else tapeLeft).coerceAtLeast(0)

  val room: Int get() = minOf(tapeLeft, shelfLeft ?: Int.MAX_VALUE).coerceAtLeast(0)

  val tapeFull: Boolean get() = tapeLeft <= 0

  val shelfFull: Boolean get() = shelfLeft?.let { it <= 0 } == true
}
