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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val ScreenAspectRatio = 4f / 3f

/** A set on its side is turned a quarter anticlockwise, so its top is at the left. */
private const val QuarterTurn = -90f
private const val HalfWay = 0.5f
private const val HalfTurn = 180f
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

/** How a television stands: lying wide, with a 4:3 tube, or on its side, with a 3:4 one. */
enum class TelevisionStance {
  Wide,
  Tall,
}

/**
 * The television that frames the picture. Lying [TelevisionStance.Wide] its screen is 4:3.
 * Under the screen is a slim chin with speaker slots, the name and a power light; it has no
 * controls.
 *
 * Standing [TelevisionStance.Tall] it is the same television on its side: the screen is 3:4, the
 * chin and what it stands on are at the right, and what is on top of it is at the left. Only the
 * set turns. The picture, the screen's corners and the [overlay] stay upright and are laid out
 * again in the screen as it then is, because a platform video surface can be neither turned nor
 * clipped. [onStood] is told the stance once the set has come to rest in it.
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
 * shadow, so they are seen to stand on it rather than in it. The shadow falls right and down
 * whichever way the set stands, and its reach to the right is outside the television's bounds.
 *
 * A screen on a hinge is folded until it is first switched [on]. It then flips out, and its tube
 * comes on once it is out, so a picture is never turned with it. It does not fold again.
 */
@Composable
fun Television(
  modifier: Modifier = Modifier,
  on: Boolean = true,
  playing: Boolean = false,
  stance: TelevisionStance = TelevisionStance.Wide,
  onStood: (TelevisionStance) -> Unit = {},
  overlay: @Composable BoxScope.() -> Unit = {},
  picture: @Composable BoxScope.() -> Unit,
) {
  val skin = LocalHardwareSet.current.television
  val measure = televisionMeasure()
  val still = LocalMotionFrozen.current || LocalReducedMotion.current
  val flip = rememberFlipOut(hinged = skin.stand == TelevisionStand.Hinge, on = on)
  val out by remember(flip) { derivedStateOf { flip == null || flip.value >= 1f } }
  val tip = remember { Tip(stance) }
  // The tube is off from the moment the set is to turn until it has come to rest.
  val standing = tip.rest == stance
  val power =
    animateFloatAsState(
      targetValue = if (on && out && standing) 1f else 0f,
      animationSpec =
        when {
          still -> snap()
          standing -> tween(Motion.Slow, easing = Motion.EaseOut)
          else -> tween(Motion.Fast)
        },
      label = "TubePower",
    )
  val stood by rememberUpdatedState(onStood)
  LaunchedEffect(tip, stance, still) {
    if (tip.rest != stance) {
      snapshotFlow { power.value <= 0f }.first { it }
      tip.turnTo(stance, skin.tip, still)
    }
    stood(stance)
  }

  Layout(
    contents =
      listOf(
        { TelevisionArt(skin, on = on, lit = on && playing, flip = flip, turned = tip::degrees) },
        { Tube(power = power, skin = skin, overlay = overlay, picture = picture) },
      ),
    modifier = modifier,
    measurePolicy = remember(measure, tip) { televisionPolicy(measure, tip) },
  )
}

/**
 * Where a television is between lying wide and standing tall. Its tube is dark while it turns:
 * the picture cannot turn with it, so it is laid out again where the set comes to rest.
 */
@Stable
private class Tip(
  stance: TelevisionStance,
) {
  /** How far it is onto its side, from 0 to 1. A set that overshoots goes past either end. */
  val turn = Animatable(stance.turn)

  /** How much of it shows, for the fade that stands in for the turn where nothing moves. */
  val shown = Animatable(1f)

  /** The stance it is at rest in, or null while it turns. */
  var rest: TelevisionStance? by mutableStateOf(stance)
    private set

  fun degrees(): Float = turn.value * QuarterTurn

  /** Turns to [stance] in the set's own [motion], or fades from one stance to the other where nothing moves. */
  suspend fun turnTo(
    stance: TelevisionStance,
    motion: TipMotion,
    still: Boolean,
  ) {
    rest = null
    if (still) {
      shown.animateTo(0f, tween(Motion.Base / 2))
      turn.snapTo(stance.turn)
    } else {
      turn.animateTo(stance.turn, tween(motion.millis, easing = motion.easing))
    }
    shown.animateTo(1f, tween(Motion.Base / 2))
    rest = stance
  }
}

private val TelevisionStance.turn: Float
  get() = if (this == TelevisionStance.Tall) 1f else 0f

/**
 * Everything of the television but what its tube shows, with the tube dark in its place. It is
 * always laid out lying wide, and is drawn [turned] by degrees about the centre of its tube.
 */
@Composable
private fun TelevisionArt(
  skin: TelevisionSkin,
  on: Boolean,
  lit: Boolean,
  flip: Animatable<Float, AnimationVector1D>?,
  turned: () -> Float,
) {
  // The top half of one box: square where it stands on the deck, which is drawn over its lower edge.
  val joined = LocalHardwareSet.current.joined && LocalStacked.current
  val shape = (skin.shape ?: Theme.shapes.lg).let { if (joined) it.squared(top = false) else it }
  val outline = Theme.colors.shadow
  val frame = Theme.borders.bold + Theme.spacing.sm
  val foot = Theme.sizes.deckFoot
  val footWidth = Theme.sizes.deckFootWidth
  val elevation = Theme.elevation.lg
  val borderWidth = Theme.borders.regular
  val tube = skin.tube.shape
  val bezel = skin.bezel
  val bezelWidth = Theme.spacing.xs * BezelShare
  val bezelCorner = Theme.spacing.sm

  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Top(skin, lit = lit)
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
          ).turnedShadow(elevation, shape, skin.shadow ?: Theme.colors.primary, turned)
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
      Spacer(
        Modifier
          .fillMaxWidth()
          .aspectRatio(ScreenAspectRatio)
          .then(
            if (bezel == null) {
              Modifier
            } else {
              // The surround is drawn into the frame round the tube, so the tube keeps its shape.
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
          ).background(HardwareColors.slot, tube)
          .border(Theme.borders.bold, outline, tube),
      )
      Chin(on, skin)
    }
  }
}

/**
 * The body's shadow, which falls right and down however far the set is [turned]: it is drawn with
 * the body, at an offset turned back by as much.
 */
private fun Modifier.turnedShadow(
  elevation: Dp,
  shape: Shape,
  color: Color,
  turned: () -> Float,
): Modifier =
  drawBehind {
    val distance = elevation.toPx()
    val back = -turned() * PI.toFloat() / HalfTurn
    translate(left = distance * (cos(back) - sin(back)), top = distance * (sin(back) + cos(back))) {
      drawOutline(shape.createOutline(size, layoutDirection, this), color)
    }
  }

/**
 * Lays the art out lying wide and draws it turned about the centre of its tube, and lays the tube
 * out upright where the art's tube is once the set is at rest. While the set turns, its size and
 * the place of its tube go from the one stance's to the other's, so what is around it moves with it.
 */
private fun televisionPolicy(
  measure: TelevisionMeasure,
  tip: Tip,
) = MultiContentMeasurePolicy { (arts, tubes), constraints ->
  val px = measure.rounded(this)
  val wide = px.lay(constraints, TelevisionStance.Wide)
  val tall = px.lay(constraints, TelevisionStance.Tall)
  val share = tip.turn.value.coerceIn(0f, 1f)
  val nearest = if (share < HalfWay) wide else tall
  val frame = px.frame.toInt()
  val long = lerp(wide.long, tall.long, share)
  val art = arts.first().measure(Constraints.fixedWidth(long + frame * 2))
  // The art's tube is 4:3 and takes its height from its width.
  val artCentre = Offset(art.width / 2f, px.top + frame + (long / ScreenAspectRatio).roundToInt() / 2f)
  val centre = lerp(wide.centre, tall.centre, share)
  val tube = tubes.first().measure(Constraints.fixed(nearest.tube.width, nearest.tube.height))
  layout(lerp(wide.size.width, tall.size.width, share), lerp(wide.size.height, tall.size.height, share)) {
    art.placeWithLayer(0, 0) {
      alpha = tip.shown.value
      translationX = centre.x - artCentre.x
      translationY = centre.y - artCentre.y
      rotationZ = tip.degrees()
      if (art.width > 0 && art.height > 0) {
        transformOrigin = TransformOrigin(artCentre.x / art.width, artCentre.y / art.height)
      }
    }
    tube.placeWithLayer(nearest.tube.left, nearest.tube.top) { alpha = if (tip.rest == null) 0f else 1f }
  }
}

/** A television at rest in a stance: its size, its tube, and the long side of that tube. */
private class Lay(
  val size: IntSize,
  val tube: IntRect,
  val long: Int,
) {
  val centre: Offset
    get() = Offset(tube.left + tube.width / 2f, tube.top + tube.height / 2f)
}

/** The television of this measure, in pixels, as wide as [constraints] let it be in a [stance]. */
private fun TelevisionMeasure.lay(
  constraints: Constraints,
  stance: TelevisionStance,
): Lay {
  val widest =
    if (constraints.hasBoundedHeight) {
      width(
        constraints.maxHeight.toFloat(),
        stance,
      ).toInt()
    } else {
      Constraints.Infinity
    }
  val width =
    minOf(constraints.maxWidth, widest).takeIf { it != Constraints.Infinity }?.coerceAtLeast(0) ?: constraints.minWidth
  val across = tube(width.toFloat(), stance).width.toInt()
  val frame = frame.toInt()
  val top = top.toInt()
  return when (stance) {
    TelevisionStance.Wide -> {
      val short = (across / ScreenAspectRatio).roundToInt()
      Lay(
        size = IntSize(width, top + frame * 2 + short + (gap + chin + foot + shadow).toInt()),
        tube = IntRect(IntOffset(frame, top + frame), IntSize(across, short)),
        long = across,
      )
    }
    TelevisionStance.Tall -> {
      // The art's tube takes its height from its width, so a tall tube is sized from its long side.
      val long = (across * ScreenAspectRatio).roundToInt()
      val short = (long / ScreenAspectRatio).roundToInt()
      Lay(
        size = IntSize(width, frame * 2 + long + shadow.toInt()),
        tube = IntRect(IntOffset(top + frame, frame), IntSize(short, long)),
        long = long,
      )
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

/**
 * The sizes of a television in either stance, from the parts of it that do not grow: what is on
 * [top] of it, the [frame] round the tube, the [gap] and the [chin] under the tube, the [foot] it
 * stands on and the [shadow] under it. The numbers are in one unit, whichever the caller has.
 *
 * Lying wide, the frame is beside the tube and the rest is above and below it. On its side the top
 * is at the left and the chin and the foot at the right, so only the frame and the shadow are above
 * and below the tube. The shadow's reach to the right is left out of both.
 */
@Immutable
internal data class TelevisionMeasure(
  val top: Float,
  val frame: Float,
  val gap: Float,
  val chin: Float,
  val foot: Float,
  val shadow: Float,
) {
  private fun beside(stance: TelevisionStance): Float =
    when (stance) {
      TelevisionStance.Wide -> frame * 2
      TelevisionStance.Tall -> top + frame * 2 + gap + chin + foot
    }

  private fun aboveAndBelow(stance: TelevisionStance): Float =
    when (stance) {
      TelevisionStance.Wide -> top + frame * 2 + gap + chin + foot + shadow
      TelevisionStance.Tall -> frame * 2 + shadow
    }

  /** How tall the television is at a [width], when its height is not limited. */
  fun height(
    width: Float,
    stance: TelevisionStance,
  ): Float = aboveAndBelow(stance) + tube(width, stance).height

  /** The widest the television can be in a [height]. */
  fun width(
    height: Float,
    stance: TelevisionStance,
  ): Float = beside(stance) + (height - aboveAndBelow(stance)).coerceAtLeast(0f) * stance.tube

  /** The tube of a television of a [width]. */
  fun tube(
    width: Float,
    stance: TelevisionStance,
  ): Size {
    val across = (width - beside(stance)).coerceAtLeast(0f)
    return Size(across, across / stance.tube)
  }

  fun height(
    width: Dp,
    stance: TelevisionStance,
  ): Dp = height(width.value, stance).dp

  /** The tube of the television that fits in a [room]: as wide as the room, or as its height allows. */
  fun tube(
    room: DpSize,
    stance: TelevisionStance,
  ): Size = tube(minOf(room.width.value, width(room.height.value, stance)), stance)

  /** The same television in whole pixels, each part rounded as a layout rounds it. */
  fun rounded(density: Density): TelevisionMeasure =
    with(density) {
      TelevisionMeasure(
        top = top.dp.roundToPx().toFloat(),
        frame = frame.dp.roundToPx().toFloat(),
        gap = gap.dp.roundToPx().toFloat(),
        chin = chin.dp.roundToPx().toFloat(),
        foot = foot.dp.roundToPx().toFloat(),
        shadow = shadow.dp.roundToPx().toFloat(),
      )
    }
}

/** The width of a tube over its height in a stance. */
private val TelevisionStance.tube: Float
  get() =
    when (this) {
      TelevisionStance.Wide -> ScreenAspectRatio
      TelevisionStance.Tall -> 1f / ScreenAspectRatio
    }

/** The television's sizes in dp. */
@Composable
internal fun televisionMeasure(): TelevisionMeasure =
  TelevisionMeasure(
    top = Theme.sizes.televisionTop.value,
    frame = (Theme.borders.bold + Theme.spacing.sm).value,
    gap = Theme.spacing.sm.value,
    chin = Theme.sizes.televisionChin.value,
    foot = Theme.sizes.deckFoot.value,
    shadow = Theme.elevation.lg.value,
  )

private val TubeShape.shape: Shape
  @Composable get() =
    when (this) {
      TubeShape.Rental -> Theme.shapes.screen
      TubeShape.Round -> RoundTube
      TubeShape.Flat -> FlatTube
      TubeShape.Monitor -> MonitorTube
    }

/**
 * What the tube shows, upright: the picture, the switch-on effect, the tube's corners and outline,
 * and the overlay. [power] is how far it is switched on, and the picture is there only while it is.
 */
@Composable
private fun Tube(
  power: State<Float>,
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
        .drawBehind { drawTubeWarmUp(power.value, lineHeight.toPx()) },
    )
    Spacer(
      Modifier
        .matchParentSize()
        .screenCorners(shape, skin.bezel ?: skin.body)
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
          TelevisionTop.None -> {}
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
    TelevisionStand.Joined -> {}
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
        TelevisionChin.Speaker -> {}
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

@Preview
@Composable
private fun TelevisionTallPreview(
  @PreviewParameter(TelevisionPowerProvider::class) on: Boolean,
) {
  Theme {
    Television(
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md),
      on = on,
      stance = TelevisionStance.Tall,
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
