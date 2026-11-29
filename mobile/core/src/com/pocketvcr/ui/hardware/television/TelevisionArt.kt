package com.pocketvcr.ui.hardware.television

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.ui.drawing.turnedShadowOffset
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.LocalStacked
import com.pocketvcr.ui.hardware.TelevisionChin
import com.pocketvcr.ui.hardware.TelevisionSkin
import com.pocketvcr.ui.hardware.TelevisionStand
import com.pocketvcr.ui.hardware.TelevisionTop
import com.pocketvcr.ui.hardware.drawEars

private const val BezelShare = 0.75f
private const val TopWidth = 3.8f
private const val SpeakerSlots = 8
private const val HandleWidth = 0.9f
private const val TallyWidth = 2.1f

// Degrees round the hinge that a folded screen rests at, edge on.
private const val HingeFolded = -86f
private const val HingeMiddle = 0.8f
private const val FlipCameraDistance = 16f
private const val EarWidth = 0.75f
private const val DialQuarter = 90f
private const val DialRest = 130f
private const val PointerLength = 0.32f
private val KnobTurns = listOf(40f, -30f, 70f)
private val SocketColors = listOf(HardwareColors.socketYellow, HardwareColors.socketWhite, HardwareColors.lampDeep)

/**
 * Draws all of the television but what its tube shows, laid out lying wide and turned about the tube's centre as far
 * as [tip] says. A hinge does not turn with it, and a joined set's square corners stay the two that meet the deck.
 */
@Composable
internal fun TelevisionArt(
  skin: TelevisionSkin,
  on: Boolean,
  lit: Boolean,
  flip: Animatable<Float, AnimationVector1D>?,
  tip: TelevisionTip,
) {
  // The top half of one box: square where it stands on the deck, which is drawn over its lower edge.
  val joined = LocalHardwareSet.current.joined && LocalStacked.current
  val round = skin.shape ?: Theme.shapes.lg
  val shape =
    if (joined &&
      round is CornerBasedShape
    ) {
      remember(round, tip) { JoinedTelevisionShape(round, tip) }
    } else {
      round
    }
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
            drawStand(skin.stand, foot.toPx(), (foot + elevation).toPx(), footWidth.toPx(), outline)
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

// Drawn with the body at an offset turned back by [turned], so it falls right and down however far the set turns.
private fun Modifier.turnedShadow(
  elevation: Dp,
  shape: Shape,
  color: Color,
  turned: () -> Float,
): Modifier =
  drawBehind {
    val cast = turnedShadowOffset(elevation.toPx(), turned())
    translate(left = cast.x, top = cast.y) {
      drawOutline(shape.createOutline(size, layoutDirection, this), color)
    }
  }

// The slot is there in every set, filled or not, so the television is the same height in every set.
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

// [turned] is in degrees.
@Composable
private fun Dial(
  turned: Float,
  knob: Color,
  ring: Color,
  pointer: Color = ring,
) {
  val still = skipMotion()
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
