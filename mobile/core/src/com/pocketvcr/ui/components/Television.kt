package com.pocketvcr.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.offsetShadow
import kotlin.math.cos
import kotlin.math.sin

private const val ScreenAspectRatio = 4f / 3f
private const val AerialLeanRadians = 0.56f
private const val AerialBaseGap = 0.5f
private const val AerialWidth = 1.6f
private const val SpeakerSlots = 8
private const val FootInset = 26f / 350f

/** The share of the switch-on time in which the picture is a line growing across the tube. */
private const val TubeLineShare = 0.35f

/**
 * The television that frames the picture. Its screen is always 4:3. Under the screen is a
 * slim chin with speaker slots, the name and a power light; it has no controls.
 *
 * [picture] is drawn inside the screen and [overlay] above everything, for controls that sit on
 * the screen. The picture may be a platform video surface, which cannot be clipped or rounded on
 * Android, so the screen's rounded corners and the switch-on effect are drawn over a rectangular
 * picture and never clip it.
 *
 * The television takes its height from its width. Where its height is limited, as beside the deck
 * on a phone on its side, it is as wide as that height allows and no wider.
 */
@Composable
fun Television(
  modifier: Modifier = Modifier,
  on: Boolean = true,
  overlay: @Composable BoxScope.() -> Unit = {},
  picture: @Composable BoxScope.() -> Unit,
) {
  val shape = Theme.shapes.lg
  val outline = Theme.colors.shadow
  val frame = Theme.borders.bold + Theme.spacing.sm
  val foot = Theme.sizes.deckFoot
  val footWidth = Theme.sizes.deckFootWidth

  Column(
    modifier = modifier.fitHeight(televisionFixedHeight(), frame * 2),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Aerial()
    Column(
      modifier =
        Modifier
          .padding(bottom = foot)
          .offsetShadow(Theme.elevation.lg, shape, Theme.colors.primary)
          .drawBehind { drawFeet(foot.toPx(), footWidth.toPx()) }
          .background(HardwareColors.televisionBody, shape)
          .border(Theme.borders.bold, outline, shape)
          .padding(frame),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
      Screen(
        on = on,
        outline = outline,
        modifier = Modifier.fillMaxWidth().aspectRatio(ScreenAspectRatio),
        overlay = overlay,
        picture = picture,
      )
      Chin(on)
    }
  }
}

/** The part of a television's height that does not grow with its width: everything but the screen. */
@Composable
internal fun televisionFixedHeight(): Dp {
  val frame = Theme.borders.bold + Theme.spacing.sm
  return aerialHeight() + frame * 2 + Theme.spacing.sm + Theme.sizes.televisionChin + Theme.sizes.deckFoot
}

@Composable
private fun aerialHeight(): Dp = Theme.sizes.televisionAerial * cos(AerialLeanRadians)

/**
 * Narrows a television to the widest it can be in the height it is given: its screen is 4:3, the
 * [sides] are beside the screen and [fixed] is everything above and below it.
 */
private fun Modifier.fitHeight(
  fixed: Dp,
  sides: Dp,
): Modifier =
  layout { measurable, constraints ->
    val widest =
      if (constraints.hasBoundedHeight) {
        ((constraints.maxHeight - fixed.roundToPx()) * ScreenAspectRatio).toInt() + sides.roundToPx()
      } else {
        Constraints.Infinity
      }
    val width = minOf(constraints.maxWidth, widest).coerceAtLeast(0)
    val placeable =
      measurable.measure(constraints.copy(minWidth = minOf(constraints.minWidth, width), maxWidth = width))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
  }

@Composable
private fun Screen(
  on: Boolean,
  outline: Color,
  modifier: Modifier,
  overlay: @Composable BoxScope.() -> Unit,
  picture: @Composable BoxScope.() -> Unit,
) {
  val still = LocalMotionFrozen.current || LocalReducedMotion.current
  val power =
    animateFloatAsState(
      targetValue = if (on) 1f else 0f,
      animationSpec = if (still) snap() else tween(Motion.Slow, easing = Motion.EaseOut),
      label = "TubePower",
    )
  val lit by remember(power) { derivedStateOf { power.value > 0f } }
  val shape = Theme.shapes.screen
  val lineHeight = Theme.borders.thin

  Box(modifier.background(HardwareColors.slot)) {
    if (lit) {
      Box(Modifier.matchParentSize(), content = picture)
    }
    Spacer(
      Modifier
        .matchParentSize()
        .drawBehind { drawTubeWarmUp(power.value, lineHeight.toPx()) },
    )
    Spacer(
      Modifier
        .matchParentSize()
        .screenCorners(shape, HardwareColors.televisionBody)
        .border(Theme.borders.bold, outline, shape),
    )
    Box(Modifier.matchParentSize(), content = overlay)
  }
}

/**
 * Covers the picture except for a hole that opens as a tube switches on: first a bright line
 * across the middle, then the full height.
 */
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

@Composable
private fun Aerial() {
  val length = Theme.sizes.televisionAerial
  val thickness = Theme.borders.bold
  val color = Theme.colors.content

  Spacer(
    Modifier
      .size(width = length * AerialWidth, height = aerialHeight())
      .drawBehind {
        val reach = length.toPx()
        val gap = reach * AerialBaseGap / 2
        val rise = Offset(reach * sin(AerialLeanRadians), -reach * cos(AerialLeanRadians))
        listOf(-1f, 1f).forEach { side ->
          val base = Offset(center.x + side * gap, size.height + thickness.toPx())
          drawLine(
            color = color,
            start = base,
            end = base + Offset(side * rise.x, rise.y - thickness.toPx()),
            strokeWidth = thickness.toPx(),
            cap = StrokeCap.Round,
          )
        }
      },
  )
}

/** The feet show under the body, which is drawn over their upper half. They stand on its shadow. */
private fun DrawScope.drawFeet(
  height: Float,
  width: Float,
) {
  listOf(FootInset * size.width, (1f - FootInset) * size.width - width).forEach { left ->
    drawRoundRect(
      color = HardwareColors.slot,
      topLeft = Offset(left, size.height - height),
      size = Size(width, height * 2),
      cornerRadius = CornerRadius(height / 2),
    )
  }
}

/** Speaker slots at the left, the name in the middle and the power light at the right. */
@Composable
private fun Chin(on: Boolean) {
  val bar = Theme.borders.regular
  val pitch = Theme.spacing.xs
  Box(Modifier.fillMaxWidth().height(Theme.sizes.televisionChin)) {
    Spacer(
      Modifier
        .align(Alignment.CenterStart)
        .fillMaxHeight()
        .width(pitch * SpeakerSlots)
        .drawBehind {
          repeat(SpeakerSlots) { index ->
            drawRoundRect(
              color = HardwareColors.televisionDetail,
              topLeft = Offset(index * pitch.toPx(), 0f),
              size = Size(bar.toPx(), size.height),
              cornerRadius = CornerRadius(bar.toPx() / 2),
            )
          }
        },
    )
    Text(
      text = Res.string.hardware_brand,
      modifier = Modifier.align(Alignment.Center),
      color = HardwareColors.powerLightOff,
      style = Theme.typography.caption,
      textAlign = TextAlign.Center,
      overflow = TextOverflow.Ellipsis,
      maxLines = 1,
    )
    Spacer(
      Modifier
        .align(Alignment.CenterEnd)
        .size(Theme.sizes.televisionLight)
        .background(
          color = if (on) Theme.colors.primary else HardwareColors.powerLightOff,
          shape = Theme.shapes.circle,
        ),
    )
  }
}

private class TelevisionPowerProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(true, false)
}

@Preview
@Composable
private fun TelevisionPreview(
  @PreviewParameter(TelevisionPowerProvider::class) on: Boolean,
) {
  Theme {
    Television(
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md),
      on = on,
    ) {
      BlueScreen(Modifier.matchParentSize())
    }
  }
}

@Preview(widthDp = 640)
@Composable
private fun TelevisionLandscapePreview(
  @PreviewParameter(TelevisionPowerProvider::class) on: Boolean,
) {
  Theme {
    Television(
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md).height(320.dp),
      on = on,
    ) {
      BlueScreen(Modifier.matchParentSize())
    }
  }
}
