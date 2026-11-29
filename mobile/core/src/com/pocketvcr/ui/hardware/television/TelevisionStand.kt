package com.pocketvcr.ui.hardware.television

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.util.lerp
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.TelevisionStand
import com.pocketvcr.ui.hardware.eachFoot

private const val LegWidth = 0.4f
private const val HingeLeft = 250f / 342f
private const val HingeWidth = 44f / 342f

/**
 * Draws what the television stands on under the body, which covers its top [tuck]. It reaches [drop] below the body,
 * past the body's shadow.
 */
internal fun DrawScope.drawStand(
  stand: TelevisionStand,
  tuck: Float,
  drop: Float,
  width: Float,
  outline: Color,
) {
  val top = size.height - tuck
  val height = tuck + drop
  when (stand) {
    TelevisionStand.Joined, TelevisionStand.Hinge -> {}
    TelevisionStand.Feet, TelevisionStand.Screws -> {
      fun foot(left: Float) =
        drawRoundRect(
          color = if (stand == TelevisionStand.Screws) outline else HardwareColors.slot,
          topLeft = Offset(left, top),
          size = Size(width, height),
          cornerRadius = CornerRadius(tuck / 2),
        )
      eachFoot(width) { foot(it) }
    }
    TelevisionStand.Legs -> {
      fun leg(left: Float) =
        drawRect(
          color = HardwareColors.woodDark,
          topLeft = Offset(left, top),
          size = Size(width * LegWidth, height),
        )
      eachFoot(width * LegWidth) { leg(it) }
    }
  }
}

/**
 * Stays put while the body turns about [centre]: drawn turned back by the [turned] degrees, under the edge that is
 * then the lower one. [share] is how far the body is onto its side.
 */
internal fun DrawScope.drawHinge(
  tuck: Float,
  drop: Float,
  centre: Offset,
  share: Float,
  turned: Float,
  outline: Color,
  stroke: Float,
) {
  val across = lerp(size.width, size.height, share)
  val left = lerp(0f, centre.x - centre.y, share) + across * HingeLeft
  val top = lerp(size.height, centre.y + centre.x, share) - tuck
  val hinge = Size(across * HingeWidth, tuck + drop)
  rotate(-turned, centre) {
    drawRect(HardwareColors.shellDetail, Offset(left, top), hinge)

    fun edge(x: Float) = drawLine(outline, Offset(x, top), Offset(x, top + hinge.height), strokeWidth = stroke)
    edge(left + stroke / 2)
    edge(left + hinge.width - stroke / 2)
  }
}
