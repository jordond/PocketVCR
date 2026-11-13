package app.bekindrewind.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.television_brand
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.locals.LocalMotionFrozen
import app.bekindrewind.ui.theme.Motion
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.offsetShadow
import kotlin.math.cos
import kotlin.math.sin

private const val ScreenAspectRatio = 4f / 3f
private const val AerialLeanRadians = 0.56f
private const val AerialBaseGap = 0.5f
private const val AerialWidth = 1.6f

/** The share of the switch-on time in which the picture is a line growing across the tube. */
private const val TubeLineShare = 0.35f

enum class TelevisionArrangement {
  Portrait,
  Landscape,
}

/**
 * The television that frames the picture. Its screen is always 4:3.
 *
 * [picture] is drawn inside the screen and [overlay] above everything, for controls that sit on
 * the screen. The picture may be a platform video surface, which cannot be clipped or rounded on
 * Android, so the screen's rounded corners and the switch-on effect are drawn over a rectangular
 * picture and never clip it.
 *
 * In [TelevisionArrangement.Portrait] the television takes its height from its width. In
 * [TelevisionArrangement.Landscape] it takes its width from its height, and is shorter than the
 * space it is given where that width would not fit.
 *
 * With [controls] the knobs and the tape speed switch work and are larger and labelled.
 * Without them the television is an ornament with two small knobs and its brand name.
 */
@Composable
fun Television(
  modifier: Modifier = Modifier,
  arrangement: TelevisionArrangement = TelevisionArrangement.Portrait,
  on: Boolean = true,
  controls: TelevisionControls? = null,
  overlay: @Composable BoxScope.() -> Unit = {},
  picture: @Composable BoxScope.() -> Unit,
) {
  val shape = Theme.shapes.lg
  val outline = Theme.colors.shadow
  val body =
    Modifier
      .offsetShadow(Theme.elevation.lg, shape, Theme.colors.primary)
      .background(HardwareColors.televisionBody, shape)
      .border(Theme.borders.bold, outline, shape)
      .padding(Theme.borders.bold + Theme.spacing.sm)

  when (arrangement) {
    TelevisionArrangement.Portrait -> {
      Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Aerial()
        Column(
          modifier = body,
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        ) {
          Screen(
            on = on,
            outline = outline,
            modifier = Modifier.fillMaxWidth().aspectRatio(ScreenAspectRatio),
            overlay = overlay,
            picture = picture,
          )
          if (controls == null) ControlStrip(on) else WorkingControlStrip(on, controls)
        }
      }
    }
    TelevisionArrangement.Landscape -> {
      val frame = (Theme.borders.bold + Theme.spacing.sm) * 2
      val strip =
        if (controls == null) Theme.sizes.televisionStripWide else Theme.sizes.televisionStripWideControls
      val beside = Theme.spacing.sm + strip
      Row(
        modifier = modifier.landscapeTelevision(frame, beside).then(body),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      ) {
        Screen(
          on = on,
          outline = outline,
          modifier =
            Modifier
              .fillMaxHeight()
              .aspectRatio(ScreenAspectRatio, matchHeightConstraintsFirst = true),
          overlay = overlay,
          picture = picture,
        )
        if (controls == null) ControlColumn(on) else WorkingControlColumn(on, controls)
      }
    }
  }
}

@Composable
private fun Screen(
  on: Boolean,
  outline: Color,
  modifier: Modifier,
  overlay: @Composable BoxScope.() -> Unit,
  picture: @Composable BoxScope.() -> Unit,
) {
  val frozen = LocalMotionFrozen.current
  val power = remember { Animatable(if (on) 1f else 0f) }
  LaunchedEffect(on, frozen) {
    val target = if (on) 1f else 0f
    if (frozen) {
      power.snapTo(target)
    } else {
      power.animateTo(target, tween(Motion.Slow, easing = Motion.EaseOut))
    }
  }
  val lit by remember { derivedStateOf { power.value > 0f } }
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
      .size(width = length * AerialWidth, height = length * cos(AerialLeanRadians))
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

@Composable
private fun ControlStrip(on: Boolean) {
  Row(
    modifier = Modifier.fillMaxWidth().height(Theme.sizes.televisionStrip),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Grille(
      Modifier.size(Theme.sizes.televisionGrille, Theme.sizes.televisionGrilleDepth),
      vertical = true,
    )
    Text(
      text = Res.string.television_brand,
      modifier = Modifier.weight(1f),
      color = HardwareColors.televisionDetail,
      style = Theme.typography.tag,
      textAlign = TextAlign.Center,
      overflow = TextOverflow.Ellipsis,
      maxLines = 1,
    )
    PowerLight(on)
    OrnamentKnob()
    OrnamentKnob()
  }
}

/**
 * Sizes a television on its side so that its 4:3 screen, the [frame] around it and what sits
 * [beside] the screen all fit: it is as tall as it is allowed, and shorter where that would make it
 * too wide.
 */
private fun Modifier.landscapeTelevision(
  frame: Dp,
  beside: Dp,
): Modifier =
  layout { measurable, constraints ->
    val framePx = frame.roundToPx()
    val fixedWidth = framePx + beside.roundToPx()
    val tallest = constraints.maxHeight
    val widest = ((constraints.maxWidth - fixedWidth) / ScreenAspectRatio).toInt() + framePx
    val height = minOf(tallest, widest).coerceAtLeast(framePx)
    val width = ((height - framePx) * ScreenAspectRatio).toInt() + fixedWidth
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
  }

@Composable
private fun ControlColumn(on: Boolean) {
  Column(
    modifier = Modifier.fillMaxHeight().width(Theme.sizes.televisionStripWide),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    OrnamentKnob()
    OrnamentKnob()
    PowerLight(on)
    Grille(
      Modifier.weight(1f).width(Theme.sizes.televisionStripWide - Theme.spacing.xs),
      vertical = false,
    )
  }
}

@Composable
private fun OrnamentKnob() {
  val shape = Theme.shapes.circle
  val notch = Theme.borders.thin
  val rim = Theme.borders.regular
  Spacer(
    Modifier
      .size(Theme.sizes.televisionKnob)
      .background(HardwareColors.televisionDetail, shape)
      .border(rim, HardwareColors.televisionDetailOutline, shape)
      .drawBehind {
        drawLine(
          color = HardwareColors.televisionBody,
          start = center,
          end = Offset(center.x, rim.toPx() + notch.toPx()),
          strokeWidth = notch.toPx(),
          cap = StrokeCap.Round,
        )
      },
  )
}

@Composable
internal fun PowerLight(on: Boolean) {
  Spacer(
    Modifier
      .size(Theme.sizes.televisionLight)
      .background(
        color = if (on) Theme.colors.primary else HardwareColors.powerLightOff,
        shape = Theme.shapes.circle,
      ),
  )
}

@Composable
internal fun Grille(
  modifier: Modifier,
  vertical: Boolean,
) {
  val bar = Theme.borders.regular
  val pitch = Theme.spacing.xs
  Spacer(modifier.drawBehind { drawGrille(bar, pitch, vertical) })
}

private fun DrawScope.drawGrille(
  bar: Dp,
  pitch: Dp,
  vertical: Boolean,
) {
  val length = if (vertical) size.width else size.height
  var position = 0f
  while (position + bar.toPx() <= length) {
    drawRect(
      color = HardwareColors.televisionDetail,
      topLeft = if (vertical) Offset(position, 0f) else Offset(0f, position),
      size = if (vertical) Size(bar.toPx(), size.height) else Size(size.width, bar.toPx()),
    )
    position += pitch.toPx()
  }
}
