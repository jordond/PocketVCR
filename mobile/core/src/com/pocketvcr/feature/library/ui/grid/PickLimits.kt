package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.tape.TapeLimits

/** The limit that is nearest while videos are picked, and so the one the bar counts against. */
internal enum class PickBound { Tape, Shelf }

/** What the bar's second line says, most pressing first. */
internal enum class PickNote { None, Tap, TapeFull, ShelfFull, InCloud }

/** What the bar's button does, and says. */
@Immutable
internal sealed interface PickAction {
  data object None : PickAction

  /** A new tape from [count] videos. */
  data class Put(
    val count: Int,
  ) : PickAction

  /** More videos for a tape that exists. */
  data class Add(
    val count: Int,
  ) : PickAction

  val enabled: Boolean get() = this !is None
}

/**
 * How many videos fit while [picked] are chosen: on a tape that holds [onTape] already and, for a
 * guest, on a shelf that holds [guestShelf] videos in all. The tighter limit decides
 * what is counted and what is left, and a tie goes to the shelf, which is the one a guest can lift.
 * [guestShelf] is null for a member, whose shelf has no limit.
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

  /** How many more videos can be picked. */
  val room: Int get() = minOf(tapeLeft, shelfLeft ?: Int.MAX_VALUE).coerceAtLeast(0)

  val tapeFull: Boolean get() = tapeLeft <= 0

  /** A guest's shelf has no room, which a tap on another video answers with the gate. */
  val shelfFull: Boolean get() = shelfLeft?.let { it <= 0 } == true
}
