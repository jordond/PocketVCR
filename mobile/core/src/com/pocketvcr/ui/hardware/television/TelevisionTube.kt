package com.pocketvcr.ui.hardware.television

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalColors
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.LocalGround
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.TelevisionSkin
import com.pocketvcr.ui.hardware.TubeShape

private val RoundTube = RoundedCornerShape(percent = 14)
private val FlatTube = RoundedCornerShape(6.dp)
private val MonitorTube = RoundedCornerShape(8.dp)

private const val TubeLineShare = 0.35f

private const val AfterglowMillis = 1400
private const val AfterglowSpot = 1.5f
private const val AfterglowHalo = 7f
private const val AfterglowHaloAlpha = 0.45f
private const val AfterglowShrink = 0.5f

internal val TubeShape.shape: Shape
  @Composable get() =
    when (this) {
      TubeShape.Rental -> Theme.shapes.screen
      TubeShape.Round -> RoundTube
      TubeShape.Flat -> FlatTube
      TubeShape.Monitor -> MonitorTube
    }

/**
 * Draws what the tube shows, upright. [cover] shuts for a turn and opens as the tube switches on. A tube that is not
 * [atRest] is the covered picture alone, with no corners, no outline and nothing to press.
 */
@Composable
internal fun TelevisionTube(
  power: State<Float>,
  cover: State<Float>,
  afterglow: State<Float>,
  atRest: Boolean,
  skin: TelevisionSkin,
  overlay: @Composable BoxScope.() -> Unit,
  picture: @Composable BoxScope.() -> Unit,
) {
  val lit by remember(power) { derivedStateOf { power.value > 0f } }
  val shape = skin.tube.shape
  val outline = Theme.colors.shadow
  val lineHeight = Theme.borders.thin

  Box(Modifier.background(HardwareColors.slot)) {
    if (lit) {
      Box(Modifier.matchParentSize(), content = picture)
    }
    Spacer(
      Modifier
        .matchParentSize()
        .drawBehind {
          drawTubeWarmUp(minOf(power.value, cover.value), lineHeight.toPx())
          drawAfterglow(afterglow.value, lineHeight.toPx())
        },
    )
    if (atRest) {
      Spacer(
        Modifier
          .matchParentSize()
          .screenCorners(shape, skin.bezel ?: skin.body)
          .border(Theme.borders.bold, outline, shape),
      )
      // The controls on the screen stand on the tube, not on the ground the set stands on.
      val screen = Ground.Screen.colors
      CompositionLocalProvider(
        LocalGround provides Ground.Screen,
        LocalColors provides screen,
        LocalContentColor provides screen.content,
      ) {
        Box(Modifier.matchParentSize(), content = overlay)
      }
    }
  }
}

// Leaves a hole that opens as the tube switches on: first a bright line across the middle, then the full height.
private fun DrawScope.drawTubeWarmUp(
  power: Float,
  lineHeight: Float,
) {
  if (power >= 1f) return
  if (power <= 0f) {
    drawRect(HardwareColors.slot)
    return
  }
  val across = (power / TubeLineShare).coerceAtMost(1f)
  val open = ((power - TubeLineShare) / (1f - TubeLineShare)).coerceIn(0f, 1f)
  val hole = Size(size.width * across, lerp(lineHeight, size.height, open))
  val left = (size.width - hole.width) / 2
  val top = (size.height - hole.height) / 2

  drawRect(HardwareColors.slot, size = Size(size.width, top))
  drawRect(
    color = HardwareColors.slot,
    topLeft = Offset(0f, top + hole.height),
    size = Size(size.width, size.height - top - hole.height),
  )
  drawRect(HardwareColors.slot, topLeft = Offset(0f, top), size = Size(left, hole.height))
  drawRect(
    color = HardwareColors.slot,
    topLeft = Offset(left + hole.width, top),
    size = Size(left, hole.height),
  )
  drawRect(
    color = HardwareColors.tubeFlash,
    topLeft = Offset(left, top),
    size = hole,
    alpha = 1f - open,
  )
}

/**
 * Gives how bright the spot in the middle of a switched-off tube is: full once the picture collapses onto it and the
 * tube is [dark], then fading. Stays 0 for a set that was never on, and where nothing moves.
 */
@Composable
internal fun rememberAfterglow(
  dark: Boolean,
  still: Boolean,
): State<Float> {
  val glow = remember { Animatable(0f) }
  var wasDark by remember { mutableStateOf(dark) }
  LaunchedEffect(dark, still) {
    val wentDark = dark && !wasDark
    wasDark = dark
    if (wentDark && !still) {
      glow.snapTo(1f)
      glow.animateTo(0f, tween(AfterglowMillis, easing = Motion.EaseIn))
    } else {
      glow.snapTo(0f)
    }
  }
  return glow.asState()
}

private fun DrawScope.drawAfterglow(
  glow: Float,
  lineHeight: Float,
) {
  if (glow <= 0f) return
  val spot = lineHeight * AfterglowSpot * lerp(AfterglowShrink, 1f, glow)
  val halo = lineHeight * AfterglowHalo
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(HardwareColors.tubeFlash.copy(alpha = glow * AfterglowHaloAlpha), Color.Transparent),
        center = center,
        radius = halo,
      ),
    radius = halo,
  )
  drawCircle(HardwareColors.tubeFlash, radius = spot, alpha = glow)
}

private fun Modifier.screenCorners(
  shape: Shape,
  color: Color,
): Modifier =
  drawWithCache {
    val corners =
      Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(size.toRect())
        addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
      }
    onDrawBehind { drawPath(corners, color) }
  }
