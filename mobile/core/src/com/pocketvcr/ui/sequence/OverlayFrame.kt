package com.pocketvcr.ui.sequence

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

@Immutable
internal data class OverlayFrame(
  val size: Size,
  val offset: Offset,
)

/**
 * Measures the node at exactly [size] and places it at its own origin, whatever the parent offers. [size] is read
 * while laying out, so a change does not recompose.
 */
internal fun Modifier.fixedSize(size: () -> Size): Modifier =
  layout { measurable, _ ->
    val fixed = size()
    val placeable = measurable.measure(Constraints.fixed(fixed.width.roundToInt(), fixed.height.roundToInt()))
    layout(placeable.width, placeable.height) { placeable.place(IntOffset.Zero) }
  }

internal fun Modifier.fixedWidth(width: () -> Float): Modifier =
  layout { measurable, _ ->
    val fixed = width().roundToInt()
    val placeable = measurable.measure(Constraints(minWidth = fixed, maxWidth = fixed))
    layout(placeable.width, placeable.height) { placeable.place(IntOffset.Zero) }
  }
