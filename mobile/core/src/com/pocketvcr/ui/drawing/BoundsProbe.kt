package com.pocketvcr.ui.drawing

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates

/**
 * Finds [inner] within [outer] once both are placed, in either order. Each node sets its own coordinates when it is
 * placed, and [bounds] is null until both are there and attached.
 */
internal class BoundsProbe {
  var outer: LayoutCoordinates? = null
  var inner: LayoutCoordinates? = null

  fun bounds(): Rect? {
    val outer = outer?.takeIf { it.isAttached } ?: return null
    val inner = inner?.takeIf { it.isAttached } ?: return null
    return outer.localBoundingBoxOf(inner, clipBounds = false)
  }
}
