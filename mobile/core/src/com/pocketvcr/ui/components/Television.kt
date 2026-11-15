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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.drawscope.Stroke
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
private const val HandleWidth = 0.9f
private const val HandleHeight = 0.5f
private const val TallyWidth = 0.22f
private const val TallyHeight = 0.5f
private const val TallyLamp = 0.3f
private const val LegWidth = 0.4f
private const val HingeWidth = 0.42f
private const val ScrewRadius = 0.14f
private const val DialQuarter = 1.5708f
private const val DialRest = -0.6f
private const val DialKnob = 0.62f
private const val DialPointer = 0.24f
private val RoundTube = RoundedCornerShape(percent = 14)
private val SocketColors = listOf(HardwareColors.socketYellow, HardwareColors.socketWhite, HardwareColors.lampRed)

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
 *
 * It is drawn in the television of [LocalHardwareSet]. Every set's is the same size, so a set
 * changes nothing around it. [playing] lights the lamp of a set that has one on top.
 */
@Composable
fun Television(
  modifier: Modifier = Modifier,
  on: Boolean = true,
  playing: Boolean = false,
  overlay: @Composable BoxScope.() -> Unit = {},
  picture: @Composable BoxScope.() -> Unit,
) {
  val skin = LocalHardwareSet.current.television
  val shape = Theme.shapes.lg
  val outline = Theme.colors.shadow
  val frame = Theme.borders.bold + Theme.spacing.sm
  val foot = Theme.sizes.deckFoot
  val footWidth = Theme.sizes.deckFootWidth

  Column(
    modifier = modifier.fitHeight(televisionFixedHeight(), frame * 2),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Top(skin, lit = on && playing)
    Column(
      modifier =
        Modifier
          .padding(bottom = foot)
          .offsetShadow(Theme.elevation.lg, shape, skin.shadow ?: Theme.colors.primary)
          .drawBehind { drawStand(skin.stand, foot.toPx(), footWidth.toPx()) }
          .background(skin.body, shape)
          .border(Theme.borders.bold, outline, shape)
          .drawBehind { if (skin.stand == TelevisionStand.Screws) drawScrews(frame.toPx(), skin.detail) }
          .padding(frame),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
      Screen(
        on = on,
        outline = outline,
        skin = skin,
        modifier = Modifier.fillMaxWidth().aspectRatio(ScreenAspectRatio),
        overlay = overlay,
        picture = picture,
      )
      Chin(on, skin)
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
  skin: TelevisionSkin,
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
  val shape = if (skin.roundTube) RoundTube else Theme.shapes.screen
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
        .screenCorners(shape, skin.body)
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

/**
 * What stands on the television. Every kind takes the height of the Rental's aerial, so the
 * television is the same height in every set.
 */
@Composable
private fun Top(
  skin: TelevisionSkin,
  lit: Boolean,
) {
  val length = Theme.sizes.televisionAerial
  val thickness = Theme.borders.bold
  val color = Theme.colors.content
  val lamp = if (lit) skin.lightOn ?: Theme.colors.primary else skin.lightOff

  Spacer(
    Modifier
      .size(width = length * AerialWidth, height = aerialHeight())
      .drawBehind {
        val stroke = thickness.toPx()
        when (skin.top) {
          TelevisionTop.None -> {
            Unit
          }
          TelevisionTop.Aerial -> {
            val reach = length.toPx()
            val gap = reach * AerialBaseGap / 2
            val rise = Offset(reach * sin(AerialLeanRadians), -reach * cos(AerialLeanRadians))
            listOf(-1f, 1f).forEach { side ->
              val base = Offset(center.x + side * gap, size.height + stroke)
              drawLine(
                color = color,
                start = base,
                end = base + Offset(side * rise.x, rise.y - stroke),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
              )
            }
          }
          TelevisionTop.Handle -> {
            val grip = Size(size.width * HandleWidth, size.height * HandleHeight)
            drawRoundRect(
              color = color,
              topLeft = Offset(center.x - grip.width / 2, size.height - grip.height + stroke),
              size = Size(grip.width, grip.height * 2),
              cornerRadius = CornerRadius(grip.height),
              style = Stroke(stroke),
            )
          }
          TelevisionTop.Tally -> {
            val housing = Size(size.width * TallyWidth, size.height * TallyHeight)
            val topLeft = Offset(center.x - housing.width / 2, size.height - housing.height + stroke)
            drawRoundRect(color, topLeft, housing, CornerRadius(stroke))
            drawCircle(lamp, housing.height * TallyLamp, Offset(center.x, topLeft.y + housing.height / 2))
          }
        }
      },
  )
}

/** What the television stands on, drawn under the body, which covers its upper half. */
private fun DrawScope.drawStand(
  stand: TelevisionStand,
  height: Float,
  width: Float,
) {
  when (stand) {
    TelevisionStand.Joined, TelevisionStand.Screws -> {
      Unit
    }
    TelevisionStand.Feet -> {
      listOf(FootInset * size.width, (1f - FootInset) * size.width - width).forEach { left ->
        drawRoundRect(
          color = HardwareColors.slot,
          topLeft = Offset(left, size.height - height),
          size = Size(width, height * 2),
          cornerRadius = CornerRadius(height / 2),
        )
      }
    }
    TelevisionStand.Legs -> {
      listOf(FootInset * size.width, (1f - FootInset) * size.width - width * LegWidth).forEach { left ->
        drawRect(
          color = HardwareColors.woodDark,
          topLeft = Offset(left, size.height - height),
          size = Size(width * LegWidth, height * 2),
        )
      }
    }
    TelevisionStand.Hinge -> {
      drawRoundRect(
        color = HardwareColors.shellDetail,
        topLeft = Offset(size.width * (1f - HingeWidth) / 2, size.height - height),
        size = Size(size.width * HingeWidth, height * 2),
        cornerRadius = CornerRadius(height),
      )
    }
  }
}

/** A screw in each corner of the frame, as a rack unit's ears have. */
private fun DrawScope.drawScrews(
  frame: Float,
  color: Color,
) {
  val radius = frame * ScrewRadius
  listOf(frame / 2, size.width - frame / 2).forEach { x ->
    listOf(frame / 2, size.height - frame / 2).forEach { y -> drawCircle(color, radius, Offset(x, y)) }
  }
}

/** The strip under the screen: what the set has there, the name in the middle and the power light at the right. */
@Composable
private fun Chin(
  on: Boolean,
  skin: TelevisionSkin,
) {
  val bar = Theme.borders.regular
  val pitch = Theme.spacing.xs
  val plate = skin.plate
  Box(
    Modifier
      .fillMaxWidth()
      .height(Theme.sizes.televisionChin)
      .then(if (plate == null) Modifier else Modifier.background(plate, Theme.shapes.xs)),
  ) {
    Spacer(
      Modifier
        .align(Alignment.CenterStart)
        .fillMaxHeight()
        .width(pitch * SpeakerSlots)
        .drawBehind {
          when (skin.chin) {
            TelevisionChin.Speaker, TelevisionChin.Sockets -> {
              repeat(SpeakerSlots) { index ->
                drawRoundRect(
                  color = skin.detail,
                  topLeft = Offset(index * pitch.toPx(), 0f),
                  size = Size(bar.toPx(), size.height),
                  cornerRadius = CornerRadius(bar.toPx() / 2),
                )
              }
            }
            TelevisionChin.Dials -> {
              // The first dial is the channel, which clicks a quarter round when the set comes on.
              drawDial(index = 0, turned = if (on) DialQuarter else 0f, skin = skin)
              drawDial(index = 1, turned = DialRest, skin = skin)
            }
          }
        },
    )
    Text(
      text = Res.string.hardware_brand,
      modifier = Modifier.align(Alignment.Center),
      color = skin.print,
      style = Theme.typography.caption,
      textAlign = TextAlign.Center,
      overflow = TextOverflow.Ellipsis,
      maxLines = 1,
    )
    Row(
      modifier = Modifier.align(Alignment.CenterEnd),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (skin.chin == TelevisionChin.Sockets) {
        SocketColors.forEach { socket ->
          Spacer(
            Modifier
              .size(Theme.sizes.televisionLight)
              .background(socket, Theme.shapes.circle)
              .border(Theme.borders.thin, skin.detail, Theme.shapes.circle),
          )
        }
      }
      Spacer(
        Modifier
          .size(Theme.sizes.televisionLight)
          .background(
            color = if (on) skin.lightOn ?: Theme.colors.primary else skin.lightOff,
            shape = Theme.shapes.circle,
          ),
      )
    }
  }
}

private fun DrawScope.drawDial(
  index: Int,
  turned: Float,
  skin: TelevisionSkin,
) {
  val radius = size.height / 2
  val center = Offset(radius + index * (size.height + radius / 2), radius)
  drawCircle(HardwareColors.dialRing, radius, center)
  drawCircle(skin.detail, radius * DialKnob, center)
  val tip = Offset(center.x + radius * DialKnob * sin(turned), center.y - radius * DialKnob * cos(turned))
  drawLine(HardwareColors.dialRing, center, tip, strokeWidth = radius * DialPointer, cap = StrokeCap.Round)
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
