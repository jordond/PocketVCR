package com.pocketvcr.ui.kit

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/**
 * Grows the element by [horizontal] on each side and by [top] above, past its parent's padding,
 * without taking more room in the parent's layout or moving what it holds. A row that scrolls
 * sideways uses it to run to the screen edge, and a scrolling list to leave room above its first
 * item for what overhangs it, where the list's own bounds would cut it.
 */
fun Modifier.bleed(
  horizontal: Dp = 0.dp,
  top: Dp = 0.dp,
): Modifier =
  layout { measurable, constraints ->
    val side = horizontal.roundToPx()
    val above = top.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = side * 2, vertical = above))
    val width = constraints.constrainWidth(placeable.width - side * 2)
    val height = constraints.constrainHeight(placeable.height - above)
    layout(width, height) {
      placeable.place(-side, -above)
    }
  }
