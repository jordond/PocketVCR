package com.pocketvcr.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.cos
import kotlin.math.sin

private const val DegreesPerTurn = 360f
private const val RadiansPerTurn = 2f * kotlin.math.PI.toFloat()

/** Every size of a reel's hub is a share of the hub's radius, so the hub scales to any drawing. */
private object ReelProportions {
  const val Spindle = 9f / 19f
  const val SpindleCore = 5f / 19f
  const val ToothOuter = 10f / 19f
  const val ToothWidth = 4f / 19f
  const val Teeth = 6
  const val HoleRadius = 1.8f / 19f
  const val HoleDistance = 14f / 19f
  const val Holes = 3
  const val HoleTurn = 1f / 12f
  const val BlurAlpha = 0.55f
}

/** The six teeth of a hub, drawn about its centre for a hub of radius 1. */
private val HubTeeth: Path =
  Path().apply {
    val half = ReelProportions.ToothWidth / 2
    repeat(ReelProportions.Teeth) { index ->
      val angle = RadiansPerTurn * index / ReelProportions.Teeth
      val corners =
        listOf(
          Offset(-half, -ReelProportions.ToothOuter),
          Offset(half, -ReelProportions.ToothOuter),
          Offset(half, -ReelProportions.SpindleCore),
          Offset(-half, -ReelProportions.SpindleCore),
        ).map { it.rotated(angle) }
      moveTo(corners.first().x, corners.first().y)
      corners.drop(1).forEach { lineTo(it.x, it.y) }
      close()
    }
  }

/** The three small holes in a hub's face, which make a slow turn readable. */
private val HubHoles: Path =
  Path().apply {
    repeat(ReelProportions.Holes) { index ->
      val angle = RadiansPerTurn * (ReelProportions.HoleTurn + index.toFloat() / ReelProportions.Holes)
      val center = Offset(0f, -ReelProportions.HoleDistance).rotated(angle)
      addOval(Rect(center, ReelProportions.HoleRadius))
    }
  }

private fun Offset.rotated(radians: Float): Offset {
  val cosine = cos(radians)
  val sine = sin(radians)
  return Offset(x * cosine - y * sine, x * sine + y * cosine)
}

/**
 * One reel: a tape pack of [packRadius] around a hub of [hubRadius], with the hub turned by
 * [turns]. [blur] is how far the teeth and the holes have smeared into a ring, from 0 to 1,
 * because at speed they would strobe. The pack's edge is [edgeWidth] wide.
 */
internal fun DrawScope.drawReel(
  center: Offset,
  packRadius: Float,
  hubRadius: Float,
  turns: Float,
  blur: Float,
  edgeWidth: Float,
) {
  val spindle = hubRadius * ReelProportions.Spindle
  val sharp = 1f - blur.coerceIn(0f, 1f)
  drawCircle(HardwareColors.tapePackEdge, packRadius + edgeWidth, center)
  drawCircle(HardwareColors.tapePack, packRadius, center)
  drawCircle(HardwareColors.hub, hubRadius, center)
  drawCircle(HardwareColors.slot, spindle, center)
  if (sharp < 1f) {
    drawCircle(HardwareColors.hub, spindle, center, alpha = (1f - sharp) * ReelProportions.BlurAlpha)
    drawCircle(HardwareColors.slot, hubRadius * ReelProportions.SpindleCore, center)
  }
  if (sharp > 0f) {
    withTransform({
      translate(center.x, center.y)
      rotate(turns.mod(1f) * DegreesPerTurn, pivot = Offset.Zero)
      scale(hubRadius, hubRadius, pivot = Offset.Zero)
    }) {
      drawPath(HubTeeth, HardwareColors.hub, alpha = sharp)
      drawPath(HubHoles, HardwareColors.slot, alpha = sharp)
    }
  }
}
