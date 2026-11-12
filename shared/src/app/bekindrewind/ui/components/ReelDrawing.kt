package app.bekindrewind.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.cos
import kotlin.math.sin

private const val DegreesPerTurn = 360f
private const val RadiansPerTurn = 2f * kotlin.math.PI.toFloat()

/** Every size of a reel's hub is a share of the hub's radius, so the hub scales to any drawing. */
private object ReelProportions {
  const val Spindle = 12f / 22f
  const val ToothInner = 6.5f / 22f
  const val ToothWidth = 4.5f / 22f
  const val ToothOverlap = 1f / 22f
  const val Teeth = 6
  const val BlurAlpha = 0.45f
  const val PackRingAlpha = 0.5f
  const val PackRingMinimumDepth = 8f / 22f
}

/** The six teeth of a hub, drawn about its centre for a hub of radius 1. */
private val HubTeeth: Path =
  Path().apply {
    val half = ReelProportions.ToothWidth / 2
    repeat(ReelProportions.Teeth) { index ->
      val angle = RadiansPerTurn * index / ReelProportions.Teeth
      val corners =
        listOf(
          Offset(-half, -ReelProportions.Spindle - ReelProportions.ToothOverlap),
          Offset(half, -ReelProportions.Spindle - ReelProportions.ToothOverlap),
          Offset(half, -ReelProportions.ToothInner),
          Offset(-half, -ReelProportions.ToothInner),
        ).map { it.rotated(angle) }
      moveTo(corners.first().x, corners.first().y)
      corners.drop(1).forEach { lineTo(it.x, it.y) }
      close()
    }
  }

private fun Offset.rotated(radians: Float): Offset {
  val cosine = cos(radians)
  val sine = sin(radians)
  return Offset(x * cosine - y * sine, x * sine + y * cosine)
}

/**
 * One reel: a tape pack of [packRadius] around a hub of [hubRadius], with the hub's teeth turned
 * by [turns]. While [blurred] the teeth are a translucent ring, because they would strobe. A
 * positive [ringWidth] adds a ring of tape layers to a deep pack; the pack edge is drawn at
 * [edgeWidth].
 */
internal fun DrawScope.drawReel(
  center: Offset,
  packRadius: Float,
  hubRadius: Float,
  turns: Float,
  blurred: Boolean,
  edgeWidth: Float,
  ringWidth: Float = 0f,
) {
  val spindle = hubRadius * ReelProportions.Spindle
  val toothInner = hubRadius * ReelProportions.ToothInner
  drawCircle(HardwareColors.tapePack, packRadius, center)
  drawCircle(
    color = HardwareColors.tapePackEdge,
    radius = packRadius,
    center = center,
    style = Stroke(edgeWidth),
  )
  if (ringWidth > 0f && packRadius - hubRadius > hubRadius * ReelProportions.PackRingMinimumDepth) {
    drawCircle(
      color = HardwareColors.tapePackEdge,
      radius = (packRadius + hubRadius) / 2,
      center = center,
      alpha = ReelProportions.PackRingAlpha,
      style = Stroke(ringWidth),
    )
  }
  drawCircle(HardwareColors.hub, hubRadius, center)
  drawCircle(HardwareColors.slot, spindle, center)
  if (blurred) {
    drawCircle(
      color = HardwareColors.hub,
      radius = (spindle + toothInner) / 2,
      center = center,
      alpha = ReelProportions.BlurAlpha,
      style = Stroke(spindle - toothInner),
    )
  } else {
    withTransform({
      translate(center.x, center.y)
      rotate(turns.mod(1f) * DegreesPerTurn, pivot = Offset.Zero)
      scale(hubRadius, hubRadius, pivot = Offset.Zero)
    }) {
      drawPath(HubTeeth, HardwareColors.hub)
    }
  }
}
