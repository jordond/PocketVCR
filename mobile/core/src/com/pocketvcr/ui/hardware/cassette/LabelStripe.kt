package com.pocketvcr.ui.hardware.cassette

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Holds one video's piece of the stripe on a cassette's label: its [share] of the stripe's length, which add up to
 * 1, and its [fill]. A piece with no fill is left as the label's paper. [filled] is how much of it is drawn, from
 * its start, for a video that is being wound on.
 */
@Immutable
internal data class LabelStripe(
  val share: Float,
  val fill: Color?,
  val filled: Float = 1f,
)

/**
 * Draws the stripes end to end from [topLeft] over [size], along its width, or its height when [down]. A gap of
 * [gap] parts them.
 */
internal fun DrawScope.drawLabelStripes(
  stripes: List<LabelStripe>,
  topLeft: Offset,
  size: Size,
  gap: Float,
  down: Boolean = false,
) {
  val length = if (down) size.height else size.width
  var at = 0f
  stripes.forEachIndexed { index, stripe ->
    val whole = length * stripe.share
    val last = index == stripes.lastIndex
    val drawn = ((if (last) whole else whole - gap) * stripe.filled).coerceAtLeast(0f)
    if (stripe.fill != null && drawn > 0f) {
      if (down) {
        drawRect(stripe.fill, topLeft + Offset(0f, at), Size(size.width, drawn))
      } else {
        drawRect(stripe.fill, topLeft + Offset(at, 0f), Size(drawn, size.height))
      }
    }
    at += whole
  }
}
