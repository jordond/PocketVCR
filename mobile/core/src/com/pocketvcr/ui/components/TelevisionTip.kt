package com.pocketvcr.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The width of a wide tube over its height. */
internal const val ScreenAspectRatio = 4f / 3f

/** A set on its side is turned a quarter anticlockwise, so its top is at the left. */
private const val QuarterTurn = -90f
private const val HalfWay = 0.5f

/** How a television stands: lying wide, with a 4:3 tube, or on its side, with a 3:4 one. */
enum class TelevisionStance {
  Wide,
  Tall,
}

/**
 * Where a television is between lying wide and standing tall. Its tube is covered while it turns:
 * the picture cannot turn with it, so it is laid out again where the set comes to rest.
 */
@Stable
internal class Tip(
  stance: TelevisionStance,
) {
  /** How far it is onto its side, from 0 to 1. A set that overshoots goes past either end. */
  var turn by mutableFloatStateOf(stance.turn)
    private set

  /** How much of it shows, for the fade that stands in for the turn where nothing moves. */
  var shown by mutableFloatStateOf(1f)
    private set

  /** The stance it is at rest in, or null while it turns. */
  var rest: TelevisionStance? by mutableStateOf(stance)
    private set

  /** How far it is onto its side, from 0 to 1, without what it overshoots by. */
  val share: Float
    get() = turn.coerceIn(0f, 1f)

  fun degrees(): Float = turn * QuarterTurn

  /**
   * Turns to [stance] in the set's own [motion]. Where nothing moves it does not turn: it fades
   * out, is in the stance, and fades in.
   */
  suspend fun turnTo(
    stance: TelevisionStance,
    motion: TipMotion,
    still: Boolean,
  ) {
    rest = null
    if (still) {
      animate(shown, 0f, animationSpec = tween(Motion.Base / 2)) { value, _ -> shown = value }
      turn = stance.turn
    } else {
      animate(turn, stance.turn, animationSpec = tween(motion.millis, easing = motion.easing)) { value, _ ->
        turn = value
      }
    }
    animate(shown, 1f, animationSpec = tween(Motion.Base / 2)) { value, _ -> shown = value }
    rest = stance
  }
}

private val TelevisionStance.turn: Float
  get() = if (this == TelevisionStance.Tall) 1f else 0f

/**
 * Lays the art out lying wide and draws it turned about the centre of its tube, and lays the tube
 * out upright where the art's tube is once the set is at rest. While the set turns, its size and
 * the place of its tube go from the one stance's to the other's, so what is around it moves with it.
 *
 * The tube holds a platform video surface, which cannot be hidden by fading it and is not taken
 * down for a turn. While the set turns the tube is a covered square at the centre, small enough to
 * be inside the art's dark tube however far round that is. It is not seen at all while a screen on
 * a hinge is [folded], when it has no picture in it.
 */
internal fun televisionPolicy(
  measure: TelevisionMeasure,
  tip: Tip,
  folded: () -> Boolean,
) = MultiContentMeasurePolicy { (arts, tubes), constraints ->
  val px = measure.rounded(this)
  val wide = px.lay(constraints, TelevisionStance.Wide)
  val tall = px.lay(constraints, TelevisionStance.Tall)
  val share = tip.share
  val frame = px.frame.toInt()
  val long = lerp(wide.long, tall.long, share)
  val art = arts.first().measure(Constraints.fixedWidth(long + frame * 2))
  // The art's tube is 4:3 and takes its height from its width.
  val short = (long / ScreenAspectRatio).roundToInt()
  val artCentre = Offset(art.width / 2f, px.top + frame + short / 2f)
  val centre = lerp(wide.centre, tall.centre, share)
  val place =
    if (tip.rest == null) {
      val side = (short / sqrt(2f)).toInt()
      IntRect(IntOffset((centre.x - side / 2f).roundToInt(), (centre.y - side / 2f).roundToInt()), IntSize(side, side))
    } else {
      (if (share < HalfWay) wide else tall).tube
    }
  val tube = tubes.first().measure(Constraints.fixed(place.width, place.height))
  layout(lerp(wide.size.width, tall.size.width, share), lerp(wide.size.height, tall.size.height, share)) {
    art.placeWithLayer(0, 0) {
      alpha = tip.shown
      // The shadow and the feet reach past the art's bounds, which a layer of its own would cut them at.
      compositingStrategy = CompositingStrategy.ModulateAlpha
      translationX = centre.x - artCentre.x
      translationY = centre.y - artCentre.y
      rotationZ = tip.degrees()
      if (art.width > 0 && art.height > 0) {
        transformOrigin = TransformOrigin(artCentre.x / art.width, artCentre.y / art.height)
      }
    }
    tube.placeWithLayer(place.left, place.top) { alpha = if (folded()) 0f else 1f }
  }
}

/** A television at rest in a stance: its size, its tube, and the long side of that tube. */
internal class Lay(
  val size: IntSize,
  val tube: IntRect,
  val long: Int,
) {
  val centre: Offset
    get() = Offset(tube.left + tube.width / 2f, tube.top + tube.height / 2f)
}

/** The television of this measure, in pixels, as wide as [constraints] let it be in a [stance]. */
internal fun TelevisionMeasure.lay(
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
        size = IntSize(width, frame * 2 + long + (shadow + under).toInt()),
        tube = IntRect(IntOffset(top + frame, frame), IntSize(short, long)),
        long = long,
      )
    }
  }
}

/**
 * The sizes of a television in either stance, from the parts of it that do not grow: what is on
 * [top] of it, the [frame] round the tube, the [gap] and the [chin] under the tube, the [foot] it
 * stands on and the [shadow] under it. The numbers are in one unit, whichever the caller has.
 *
 * Lying wide, the frame is beside the tube and the rest is above and below it. On its side the top
 * is at the left and the chin and the foot at the right, so only the frame and the shadow are above
 * and below the tube. Lying wide, the shadow's reach to the right is left out. On its side that is
 * the reach of what it stands on, which passes the shadow.
 */
@Immutable
internal data class TelevisionMeasure(
  val top: Float,
  val frame: Float,
  val gap: Float,
  val chin: Float,
  val foot: Float,
  val shadow: Float,
  /** The room under a set on its side for what stays under it: the hinge it twists on, or the deck it is joined to. */
  val under: Float = 0f,
) {
  private fun beside(stance: TelevisionStance): Float =
    when (stance) {
      TelevisionStance.Wide -> frame * 2
      TelevisionStance.Tall -> top + frame * 2 + gap + chin + foot
    }

  private fun aboveAndBelow(stance: TelevisionStance): Float =
    when (stance) {
      TelevisionStance.Wide -> top + frame * 2 + gap + chin + foot + shadow
      TelevisionStance.Tall -> frame * 2 + shadow + under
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
        under = under.dp.roundToPx().toFloat(),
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

/** The sizes of the television of [LocalHardwareSet], in dp. */
@Composable
internal fun televisionMeasure(): TelevisionMeasure {
  val stand = LocalHardwareSet.current.television.stand
  val stays = stand == TelevisionStand.Hinge || stand == TelevisionStand.Joined
  return TelevisionMeasure(
    top = Theme.sizes.televisionTop.value,
    frame = (Theme.borders.bold + Theme.spacing.sm).value,
    gap = Theme.spacing.sm.value,
    chin = Theme.sizes.televisionChin.value,
    foot = Theme.sizes.deckFoot.value,
    shadow = Theme.elevation.lg.value,
    under = if (stays) Theme.sizes.deckFoot.value else 0f,
  )
}
