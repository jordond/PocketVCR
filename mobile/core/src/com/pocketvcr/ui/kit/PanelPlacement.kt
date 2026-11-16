package com.pocketvcr.ui.kit

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize

/** Where a panel goes against what it was opened from. */
enum class PanelSide {
  /** Beside the anchor at its top, after it where there is room and before it otherwise. */
  Beside,

  /** Over the anchor with their end edges in line, or under it where there is no room. */
  Above,
}

/**
 * The top left of a [panel] opened from [anchor], in the pixels of a [window] that starts at zero.
 * The panel stays [margin] inside the window whatever the anchor, and under [fold], the bounds of
 * a fold that lies across the window, so that none of it is on the fold or over the picture above
 * it. With no anchor it is centred in the room it has.
 */
internal fun placePanel(
  anchor: IntRect?,
  panel: IntSize,
  window: IntSize,
  side: PanelSide,
  gap: Int,
  margin: Int,
  rightToLeft: Boolean = false,
  fold: IntRect? = null,
): IntOffset {
  val room =
    IntRect(
      left = margin,
      top = (fold?.bottom ?: 0) + margin,
      right = window.width - margin,
      bottom = window.height - margin,
    )
  val x: Int
  val y: Int
  when {
    anchor == null -> {
      x = room.left + (room.width - panel.width) / 2
      y = room.top + (room.height - panel.height) / 2
    }
    side == PanelSide.Beside -> {
      val after = anchor.right + gap
      val before = anchor.left - gap - panel.width
      val first = if (rightToLeft) before else after
      val second = if (rightToLeft) after else before
      x = listOf(first, second).firstOrNull { it >= room.left && it + panel.width <= room.right } ?: first
      y = anchor.top
    }
    else -> {
      val over = anchor.top - gap - panel.height
      x = if (rightToLeft) anchor.left else anchor.right - panel.width
      y = if (over >= room.top) over else anchor.bottom + gap
    }
  }
  return IntOffset(
    x = x.coerceIn(room.left, maxOf(room.left, room.right - panel.width)),
    y = y.coerceIn(room.top, maxOf(room.top, room.bottom - panel.height)),
  )
}
