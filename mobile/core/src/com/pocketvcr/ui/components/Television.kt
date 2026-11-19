package com.pocketvcr.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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

private const val ScreenAspectRatio = 4f / 3f
private const val BezelShare = 0.75f
private const val TopWidth = 3.8f
private const val SpeakerSlots = 8
private const val FootInset = 26f / 350f
private const val HandleWidth = 0.9f
private const val LegWidth = 0.4f
private const val TallyWidth = 2.1f
private const val HingeLeft = 250f / 342f
private const val HingeWidth = 44f / 342f

/** A screen on a hinge rests folded this far round it, edge on, and flips out in this long. */
private const val HingeFolded = -86f
private const val HingeMiddle = 0.8f
private const val FlipMillis = 500
private const val FlipCameraDistance = 16f
private const val EarWidth = 0.75f
private const val ScrewRadius = 0.2f
private const val DialQuarter = 90f
private const val DialRest = 130f
private const val PointerLength = 0.32f
private val KnobTurns = listOf(40f, -30f, 70f)
private val RoundTube = RoundedCornerShape(percent = 14)
private val FlatTube = RoundedCornerShape(6.dp)
private val MonitorTube = RoundedCornerShape(8.dp)
private val SocketColors = listOf(HardwareColors.socketYellow, HardwareColors.socketWhite, HardwareColors.lampDeep)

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
 * changes nothing around it. [playing] lights the lamp of a set that has one on top. No set has an
 * aerial.
 *
 * The body's offset shadow falls on what the television stands on, and the feet reach below the
 * shadow, so they are seen to stand on it rather than in it.
 *
 * A screen on a hinge is folded until it is first switched [on]. It then flips out, and its tube
 * comes on once it is out, so a picture is never turned with it. It does not fold again.
 */
@Composable
fun Television(
  modifier: Modifier = Modifier,
  on: Boolean = true,
  playing: Boolean = false,
  overlay: @Composable BoxScope.() -> Unit = {},
  picture: @Composable BoxScope.() -> Unit,
) {
  val set = LocalHardwareSet.current
  val skin = set.television
  // The top half of one box: square where it stands on the deck, which is drawn over its lower edge.
  val joined = set.joined && LocalStacked.current
  val shape = (skin.shape ?: Theme.shapes.lg).let { if (joined) it.squared(top = false) else it }
  val outline = Theme.colors.shadow
  val frame = Theme.borders.bold + Theme.spacing.sm
  val foot = Theme.sizes.deckFoot
  val footWidth = Theme.sizes.deckFootWidth
  val elevation = Theme.elevation.lg
  val borderWidth = Theme.borders.regular
  val flip = rememberFlipOut(hinged = skin.stand == TelevisionStand.Hinge, on = on)
  val out by remember(flip) { derivedStateOf { flip == null || flip.value >= 1f } }

  Column(
    modifier = modifier.fitHeight(televisionFixedHeight(), frame * 2),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Top(skin, lit = on && playing)
    Column(
      modifier =
        Modifier
          .padding(bottom = foot + elevation)
          .then(
            if (flip == null) {
              Modifier
            } else {
              Modifier.graphicsLayer {
                rotationY = HingeFolded * (1f - flip.value)
                transformOrigin = TransformOrigin(HingeMiddle, 0.5f)
                cameraDistance = FlipCameraDistance
              }
            },
          ).offsetShadow(elevation, shape, skin.shadow ?: Theme.colors.primary)
          .drawBehind {
            drawStand(skin.stand, foot.toPx(), (foot + elevation).toPx(), footWidth.toPx(), outline, borderWidth.toPx())
          }.background(skin.body, shape)
          .border(Theme.borders.bold, outline, shape)
          .drawBehind {
            if (skin.stand ==
              TelevisionStand.Screws
            ) {
              drawEars(frame.toPx() * EarWidth, outline, borderWidth.toPx())
            }
          }.padding(frame),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
      Screen(
        on = on && out,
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

/**
 * How far a [hinged] screen has flipped out, from 0 (folded) to 1, or null for a television that
 * has no hinge. It starts out where the television is [on] from the first, or where nothing moves.
 */
@Composable
private fun rememberFlipOut(
  hinged: Boolean,
  on: Boolean,
): Animatable<Float, AnimationVector1D>? {
  if (!hinged) return null
  val still = LocalMotionFrozen.current || LocalReducedMotion.current
  val flip = remember { Animatable(if (on || still) 1f else 0f) }
  LaunchedEffect(on, still) {
    when {
      !on -> Unit
      still -> flip.snapTo(1f)
      else -> flip.animateTo(1f, tween(FlipMillis, easing = Motion.EaseOut))
    }
  }
  return flip
}

/**
 * How far a deck reaches up under the television of a joined set that stands on it: past the room
 * for a stand and the shadow, and over the body's lower edge, so the two share one line.
 */
@Composable
internal fun televisionJoinOverlap(): Dp = Theme.sizes.deckFoot + Theme.elevation.lg + Theme.borders.bold

/** The part of a television's height that does not grow with its width: everything but the screen. */
@Composable
internal fun televisionFixedHeight(): Dp {
  val frame = Theme.borders.bold + Theme.spacing.sm
  return Theme.sizes.televisionTop + frame * 2 + Theme.spacing.sm + Theme.sizes.televisionChin +
    Theme.sizes.deckFoot + Theme.elevation.lg
}

/** How tall a television is at a width, when its height is not limited. */
@Immutable
internal class TelevisionHeight(
  private val fixed: Dp,
  private val sides: Dp,
) {
  fun at(width: Dp): Dp = fixed + (width - sides).coerceAtLeast(0.dp) / ScreenAspectRatio
}

@Composable
internal fun televisionHeight(): TelevisionHeight =
  TelevisionHeight(fixed = televisionFixedHeight(), sides = (Theme.borders.bold + Theme.spacing.sm) * 2)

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
  val shape =
    when (skin.tube) {
      TubeShape.Rental -> Theme.shapes.screen
      TubeShape.Round -> RoundTube
      TubeShape.Flat -> FlatTube
      TubeShape.Monitor -> MonitorTube
    }
  val lineHeight = Theme.borders.thin
  val bezel = skin.bezel
  val bezelWidth = Theme.spacing.xs * BezelShare
  val bezelCorner = Theme.spacing.sm

  Box(
    modifier
      .then(
        if (bezel == null) {
          Modifier
        } else {
          // The surround is drawn into the frame round the tube, so the tube keeps its 4:3.
          Modifier.drawBehind {
            val reach = bezelWidth.toPx()
            drawRoundRect(
              color = bezel,
              topLeft = Offset(-reach, -reach),
              size = Size(size.width + reach * 2, size.height + reach * 2),
              cornerRadius = CornerRadius(bezelCorner.toPx() + reach),
            )
          }
        },
      ).background(HardwareColors.slot),
  ) {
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
        .screenCorners(shape, bezel ?: skin.body)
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
 * What stands on the television. The slot is there in every set, with or without something in it,
 * so the television is the same height in every set.
 */
@Composable
private fun Top(
  skin: TelevisionSkin,
  lit: Boolean,
) {
  val height = Theme.sizes.televisionTop
  val thickness = Theme.borders.bold
  val color = Theme.colors.content
  val lamp = if (lit) skin.lampOn ?: skin.lightOn ?: Theme.colors.primary else skin.lampOff ?: skin.lightOff
  val tallyCorner = Theme.spacing.xxs

  Spacer(
    Modifier
      .size(width = height * TopWidth, height = height)
      .drawBehind {
        val stroke = thickness.toPx()
        when (skin.top) {
          TelevisionTop.None -> {
            Unit
          }
          TelevisionTop.Handle -> {
            val grip = Size(size.width * HandleWidth, size.height)
            drawRoundRect(
              color = color,
              topLeft = Offset(center.x - grip.width / 2, size.height - grip.height + stroke),
              size = Size(grip.width, grip.height * 2),
              cornerRadius = CornerRadius(grip.height),
              style = Stroke(stroke),
            )
          }
          TelevisionTop.Tally -> {
            // A lamp the width of two of its heights, on the top edge, lit red on air.
            val housing = Size(size.height * TallyWidth, size.height)
            val topLeft = Offset(center.x - housing.width / 2, stroke)
            val corner = CornerRadius(tallyCorner.toPx())
            val lens =
              Path().apply {
                addRoundRect(
                  RoundRect(
                    rect = Rect(topLeft, housing),
                    topLeft = corner,
                    topRight = corner,
                    bottomRight = CornerRadius.Zero,
                    bottomLeft = CornerRadius.Zero,
                  ),
                )
              }
            drawPath(lens, lamp)
            drawPath(lens, color, style = Stroke(stroke))
          }
        }
      },
  )
}

/**
 * What the television stands on, drawn under the body, which covers its top [tuck]. It reaches
 * [drop] below the body, past the body's shadow.
 */
private fun DrawScope.drawStand(
  stand: TelevisionStand,
  tuck: Float,
  drop: Float,
  width: Float,
  outline: Color,
  stroke: Float,
) {
  val top = size.height - tuck
  val height = tuck + drop
  when (stand) {
    TelevisionStand.Joined -> {
      Unit
    }
    TelevisionStand.Feet, TelevisionStand.Screws -> {
      listOf(FootInset * size.width, (1f - FootInset) * size.width - width).forEach { left ->
        drawRoundRect(
          color = if (stand == TelevisionStand.Screws) outline else HardwareColors.slot,
          topLeft = Offset(left, top),
          size = Size(width, height),
          cornerRadius = CornerRadius(tuck / 2),
        )
      }
    }
    TelevisionStand.Legs -> {
      listOf(FootInset * size.width, (1f - FootInset) * size.width - width * LegWidth).forEach { left ->
        drawRect(
          color = HardwareColors.woodDark,
          topLeft = Offset(left, top),
          size = Size(width * LegWidth, height),
        )
      }
    }
    TelevisionStand.Hinge -> {
      // The hinge the screen flips out on: a short block toward the right that meets the camera body.
      val left = size.width * HingeLeft
      val hinge = Size(size.width * HingeWidth, height)
      drawRect(HardwareColors.shellDetail, Offset(left, top), hinge)
      listOf(left + stroke / 2, left + hinge.width - stroke / 2).forEach { x ->
        drawLine(outline, Offset(x, top), Offset(x, top + hinge.height), strokeWidth = stroke)
      }
    }
  }
}

/** A rack unit's ears: a strip down each side, set off by a line, with a screw near each end. */
internal fun DrawScope.drawEars(
  ear: Float,
  color: Color,
  stroke: Float,
) {
  val radius = ear * ScrewRadius
  listOf(ear, size.width - ear).forEach { x ->
    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
  }
  listOf(ear / 2, size.width - ear / 2).forEach { x ->
    listOf(ear + radius, size.height - ear - radius).forEach { y -> drawCircle(color, radius, Offset(x, y)) }
  }
}

/**
 * The strip under the screen: speaker slots at the left, the name in the middle, and at the right
 * what the set has there before its power light.
 */
@Composable
private fun Chin(
  on: Boolean,
  skin: TelevisionSkin,
) {
  val bar = Theme.borders.regular
  val pitch = Theme.spacing.xxs + Theme.borders.thin
  val plate = skin.plate
  val outline = Theme.colors.shadow
  Box(
    Modifier
      .fillMaxWidth()
      .height(Theme.sizes.televisionChin)
      .then(
        if (plate == null) {
          Modifier
        } else {
          Modifier
            .background(plate, Theme.shapes.xs)
            .border(Theme.borders.thin, outline, Theme.shapes.xs)
            .padding(horizontal = Theme.spacing.xxs)
        },
      ),
  ) {
    Spacer(
      Modifier
        .align(Alignment.CenterStart)
        .fillMaxHeight()
        .padding(vertical = Theme.borders.thin)
        .width(pitch * SpeakerSlots)
        .drawBehind {
          repeat(SpeakerSlots) { index ->
            drawRect(
              color = skin.detail,
              topLeft = Offset(index * pitch.toPx(), 0f),
              size = Size(bar.toPx(), size.height),
            )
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
      when (skin.chin) {
        TelevisionChin.Speaker -> {
          Unit
        }
        TelevisionChin.Sockets -> {
          SocketColors.forEach { socket ->
            Spacer(
              Modifier
                .size(Theme.sizes.televisionLight + Theme.borders.thin)
                .background(outline, Theme.shapes.circle)
                .border(Theme.borders.regular, socket, Theme.shapes.circle),
            )
          }
        }
        TelevisionChin.Dials -> {
          // The first dial is the channel, which clicks a quarter round when the set comes on.
          Dial(turned = if (on) DialQuarter else 0f, knob = HardwareColors.shell, ring = HardwareColors.dialRing)
          Dial(turned = DialRest, knob = HardwareColors.shell, ring = HardwareColors.dialRing)
        }
        TelevisionChin.Knobs -> {
          KnobTurns.forEach { turned ->
            Dial(turned = turned, knob = HardwareColors.knob, ring = outline, pointer = HardwareColors.hub)
          }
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

/** A round dial or trim knob [turned] by degrees, with a pointer from its rim. */
@Composable
private fun Dial(
  turned: Float,
  knob: Color,
  ring: Color,
  pointer: Color = ring,
) {
  val still = LocalMotionFrozen.current || LocalReducedMotion.current
  val turn by animateFloatAsState(
    targetValue = turned,
    animationSpec = if (still) snap() else tween(Motion.Fast, easing = Motion.EaseOut),
    label = "Dial",
  )
  val stroke = Theme.borders.thin
  Spacer(
    Modifier
      .size(Theme.sizes.televisionChin)
      .rotate(turn)
      .background(knob, Theme.shapes.circle)
      .border(Theme.borders.thin, ring, Theme.shapes.circle)
      .drawBehind {
        val rim = stroke.toPx()
        drawLine(
          color = pointer,
          start = Offset(center.x, rim),
          end = Offset(center.x, rim + size.height * PointerLength),
          strokeWidth = rim,
        )
      },
  )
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
