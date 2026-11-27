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
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.LocalColors
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.LocalGround
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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

/** How long the spot a tube collapses to goes on glowing after the set is off. */
private const val AfterglowMillis = 1400
private const val AfterglowSpot = 1.5f
private const val AfterglowHalo = 7f
private const val AfterglowHaloAlpha = 0.45f
private const val AfterglowShrink = 0.5f

/**
 * The television that frames the picture. Lying [TelevisionStance.Wide] its screen is 4:3.
 * Under the screen is a slim chin with speaker slots, the name and a power light; it has no
 * controls.
 *
 * Standing [TelevisionStance.Tall] it is the same television on its side: the screen is 3:4, the
 * chin and what it stands on are at the right, and what is on top of it is at the left. Only the
 * set turns. The picture, the screen's corners and the [overlay] stay upright and are laid out
 * again in the screen as it then is, because a platform video surface can be neither turned nor
 * clipped. A change of stance tips the set over, in its own way ([TipMotion]); where [tips] is
 * false the set is in the new stance at once. [onStood] is told the stance once the set has come
 * to rest in it.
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
 * whichever way the set stands. Lying wide, its reach to the right is outside the television's
 * bounds; on its side, that is the reach of what it stands on, which passes the shadow.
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
  tips: Boolean = true,
  onStood: (TelevisionStance) -> Unit = {},
  overlay: @Composable BoxScope.() -> Unit = {},
  picture: @Composable BoxScope.() -> Unit,
) {
  val skin = LocalHardwareSet.current.television
  val measure = televisionMeasure()
  val still = LocalMotionFrozen.current || LocalReducedMotion.current
  val flip = rememberFlipOut(hinged = skin.stand == TelevisionStand.Hinge, on = on)
  val out by remember(flip) { derivedStateOf { flip == null || flip.value >= 1f } }
  // A set that does not tip is a new one at rest in each stance it is given, so nothing is written while composing.
  val tip = remember(stance.takeIf { !tips }) { Tip(stance) }
  val standing = tip.rest == stance
  val power =
    animateFloatAsState(
      targetValue = if (on && out) 1f else 0f,
      animationSpec = if (still) snap() else tween(Motion.Slow, easing = Motion.EaseOut),
      label = "TubePower",
    )
  val dark by remember(power) { derivedStateOf { power.value <= 0f } }
  val afterglow = rememberAfterglow(dark, still)
  // The tube is covered from the moment the set is to turn until it has come to rest, and the
  // picture stays in it under the cover: a turn does not take the platform surface down.
  val cover =
    animateFloatAsState(
      targetValue = if (standing) 1f else 0f,
      animationSpec =
        when {
          still || (dark && !standing) -> snap()
          standing -> tween(Motion.Slow, easing = Motion.EaseOut)
          else -> tween(Motion.Fast)
        },
      label = "TubeCover",
    )
  val stood by rememberUpdatedState(onStood)
  val off by rememberUpdatedState(!on)
  LaunchedEffect(tip, stance, still) {
    if (tip.rest != stance) {
      // Covered first, and a screen on a hinge flips out before it twists.
      snapshotFlow { (cover.value <= 0f || power.value <= 0f) && (out || off) }.first { it }
      tip.turnTo(stance, skin.tip, still)
    }
    stood(stance)
  }

  Layout(
    contents =
      listOf(
        { TelevisionArt(skin, on = on, lit = on && playing, flip = flip, tip = tip) },
        {
          // Its corners, outline and overlay are for a tube at rest in a set that is out.
          Tube(
            power = power,
            cover = cover,
            afterglow = afterglow,
            atRest = tip.rest != null && out,
            skin = skin,
            overlay = overlay,
            picture = picture,
          )
        },
      ),
    modifier = modifier,
    measurePolicy = remember(measure, tip, flip) { televisionPolicy(measure, tip, folded = { !out }) },
  )
}

/**
 * Everything of the television but what its tube shows, with the tube dark in its place. It is
 * always laid out lying wide, and is drawn turned about the centre of its tube, as far as [tip]
 * says.
 *
 * Two things do not turn with it. A hinge stays under the screen, which twists on it. And the
 * television of a joined set swivels on its deck, so its square corners are the two that meet the
 * deck however far round it is.
 */
@Composable
private fun TelevisionArt(
  skin: TelevisionSkin,
  on: Boolean,
  lit: Boolean,
  flip: Animatable<Float, AnimationVector1D>?,
  tip: Tip,
) {
  // The top half of one box: square where it stands on the deck, which is drawn over its lower edge.
  val joined = LocalHardwareSet.current.joined && LocalStacked.current
  val round = skin.shape ?: Theme.shapes.lg
  val shape = if (joined && round is CornerBasedShape) remember(round, tip) { OnTheDeck(round, tip) } else round
  val turned = tip::degrees
  val gap = Theme.spacing.sm
  val chin = Theme.sizes.televisionChin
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
            if (skin.stand == TelevisionStand.Hinge) {
              // The tube's centre, which the body turns about: half of what the frame, the gap and the chin leave.
              val centre = Offset(size.width / 2, (size.height - (gap + chin).toPx()) / 2)
              drawHinge(
                foot.toPx(),
                (foot + elevation).toPx(),
                centre,
                tip.share,
                turned(),
                outline,
                borderWidth.toPx(),
              )
            }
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
 * [cover] is how far the cover over the picture is open: it shuts for a turn and opens as the tube
 * switches on does. [afterglow] is how bright the spot left by a tube that was switched off still
 * is. A tube that is not [atRest] is the covered picture alone, with no corners, no outline and
 * nothing to press.
 */
@Composable
private fun Tube(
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

/**
 * How bright the spot in the middle of a tube is once the set is switched off: full when the
 * picture has collapsed onto it and the tube is [dark], then fading. It is 0 for a set that was
 * never on, and where nothing moves.
 */
@Composable
private fun rememberAfterglow(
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

/** The spot a switched-off tube leaves in its middle, with the glow round it, shrinking as it fades. */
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
    TelevisionStand.Joined, TelevisionStand.Hinge -> {}
    TelevisionStand.Feet, TelevisionStand.Screws -> {
      fun foot(left: Float) =
        drawRoundRect(
          color = if (stand == TelevisionStand.Screws) outline else HardwareColors.slot,
          topLeft = Offset(left, top),
          size = Size(width, height),
          cornerRadius = CornerRadius(tuck / 2),
        )
      foot(FootInset * size.width)
      foot((1f - FootInset) * size.width - width)
    }
    TelevisionStand.Legs -> {
      fun leg(left: Float) =
        drawRect(
          color = HardwareColors.woodDark,
          topLeft = Offset(left, top),
          size = Size(width * LegWidth, height),
        )
      leg(FootInset * size.width)
      leg((1f - FootInset) * size.width - width * LegWidth)
    }
  }
}

/**
 * The hinge the screen flips out on and twists on: a short block under it, toward the right, that
 * meets the camera body. It is drawn with the body, under it, and stays where it is while the body
 * turns about [centre]: it is drawn turned back by the [turned] degrees, under the edge that is
 * then the lower one. [share] is how far the body is onto its side, where its height is its width.
 */
private fun DrawScope.drawHinge(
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

/**
 * The shape of a joined set's television however far it is onto its side: its square corners are
 * the two that meet the deck. Lying wide those are its lower two. On its side its left edge is the
 * lower one, so they are its two at the left, and the radius goes from the one corner to the other
 * over the turn. It reads the turn when it is drawn, so the turn does not recompose the set, and
 * its corners are the same in a right-to-left layout, since the set turns the same way there.
 */
private class OnTheDeck(
  private val round: CornerBasedShape,
  private val tip: Tip,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val share = tip.share
    return round
      .copy(
        topStart = round.topStart.scaled(1f - share),
        bottomEnd = round.bottomEnd.scaled(share),
        bottomStart = ZeroCornerSize,
      ).createOutline(size, LayoutDirection.Ltr, density)
  }
}

private fun CornerSize.scaled(by: Float): CornerSize =
  when {
    by >= 1f -> this
    by <= 0f -> ZeroCornerSize
    else -> ScaledCorner(this, by)
  }

private data class ScaledCorner(
  val corner: CornerSize,
  val by: Float,
) : CornerSize {
  override fun toPx(
    shapeSize: Size,
    density: Density,
  ): Float = corner.toPx(shapeSize, density) * by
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
