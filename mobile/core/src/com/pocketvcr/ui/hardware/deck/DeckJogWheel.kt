package com.pocketvcr.ui.hardware.deck

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.motion.rememberLoopPhase
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.drawing.degreesToRadians
import com.pocketvcr.ui.hardware.DeckSkin
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.KeyHoldEffect
import com.pocketvcr.ui.hardware.KeyHoldTracker
import com.pocketvcr.ui.hardware.outline
import org.jetbrains.compose.resources.stringResource
import kotlin.math.cos
import kotlin.math.sin

private const val FullTurn = 360f
private const val RingShare = 0.94f
private const val JogShare = 0.66f
private const val DimpleShare = 0.2f
private const val DimpleReach = 0.55f
private const val MarkLength = 0.16f

// In degrees.
private const val DimpleRest = -45f
private const val Nudge = 40f
private const val TurnMillis = 900

/**
 * Draws rewind and fast forward as the halves of one jog wheel, each a key in every way but its drawing: a tap, a
 * hold, the light and what a screen reader hears.
 */
@Composable
internal fun DeckJogWheel(
  keys: DeckKeys,
  skin: DeckSkin,
  modifier: Modifier = Modifier,
) {
  val rewind = remember { MutableInteractionSource() }
  val forward = remember { MutableInteractionSource() }
  val rewindDown by rewind.collectIsPressedAsState()
  val forwardDown by forward.collectIsPressedAsState()
  val still = skipMotion()
  val winding =
    when (keys.active.takeIf { keys.enabled }) {
      TransportButton.Rewind -> -1
      TransportButton.FastForward -> 1
      else -> 0
    }
  val lean by animateFloatAsState(
    targetValue =
      if (rewindDown) {
        -Nudge
      } else if (forwardDown) {
        Nudge
      } else {
        0f
      },
    animationSpec = if (still) snap() else tween(Motion.Fast),
    label = "JogLean",
  )
  val turn = if (winding != 0 && !still) rememberLoopPhase(TurnMillis, label = "JogTurn") else null
  val shape = skin.keys.shape.outline()
  val lip = Theme.elevation.sm
  val line = Theme.borders.thin
  val plate = HardwareColors.knob
  val outline = skin.keys.outline
  val mark = skin.displayGlow

  Row(
    modifier =
      modifier
        .padding(bottom = lip)
        .drawBehind {
          val under = shape.createOutline(size, layoutDirection, this)
          translate(top = lip.toPx()) { drawOutline(under, skin.keys.lip) }
          drawOutline(under, plate)
        }.border(line, outline, shape)
        .drawWithContent {
          drawContent()
          val angle = DimpleRest + lean + (turn?.value ?: 0f) * FullTurn * winding
          drawWheel(angle, outline, mark, line.toPx())
        },
  ) {
    JogSide(TransportButton.Rewind, keys, skin, rewind, Alignment.Start, Modifier.weight(1f).fillMaxHeight())
    JogSide(TransportButton.FastForward, keys, skin, forward, Alignment.End, Modifier.weight(1f).fillMaxHeight())
  }
}

@Composable
private fun JogSide(
  button: TransportButton,
  keys: DeckKeys,
  skin: DeckSkin,
  interactionSource: MutableInteractionSource,
  edge: Alignment.Horizontal,
  modifier: Modifier = Modifier,
) {
  val hold = remember { KeyHoldTracker() }
  KeyHoldEffect(interactionSource, hold) { held -> keys.onHold(button, held) }
  val active = button == keys.active
  val running = active && keys.enabled
  val focused by (interactionSource as InteractionSource).collectIsFocusedAsState()
  val ink = if (keys.enabled) HardwareColors.hub else skin.keys.inkOff

  Column(
    modifier =
      modifier
        .testTag(button.testTag)
        .semantics { selected = active }
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          enabled = keys.enabled,
          role = Role.Button,
          onClick = { if (!hold.consumeClick()) keys.onCommand(button) },
        ).then(
          if (focused) {
            Modifier.border(
              Theme.borders.thin,
              Theme.colors.focusRing,
              skin.keys.shape.outline(),
            )
          } else {
            Modifier
          },
        ).padding(horizontal = Theme.spacing.xs),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs, Alignment.CenterVertically),
    horizontalAlignment = edge,
  ) {
    Spacer(
      Modifier
        .size(width = Theme.sizes.hardwareKeyLight, height = Theme.borders.regular)
        .background(if (running) skin.displayGlow else skin.keys.inkOff, Theme.shapes.pill),
    )
    Icon(
      icon = button.icon(keys.playing),
      contentDescription = stringResource(button.label(keys.playing)),
      modifier = if (running) runningIconMotion(button, keys.playing) else Modifier,
      tint = ink,
    )
  }
}

// [angle] is in degrees from the right.
private fun DrawScope.drawWheel(
  angle: Float,
  outline: Color,
  mark: Color,
  line: Float,
) {
  val ring = size.height / 2f * RingShare
  val jog = ring * JogShare
  val radians = degreesToRadians(angle)
  drawCircle(HardwareColors.shellRaised, ring)
  drawCircle(outline, ring, style = Stroke(line))
  drawLine(
    color = mark,
    start = center - Offset(0f, ring - line),
    end = center - Offset(0f, ring - line - ring * MarkLength),
    strokeWidth = line,
  )
  drawCircle(HardwareColors.shellEmboss, jog)
  drawCircle(outline, jog, style = Stroke(line))
  drawCircle(
    color = HardwareColors.knob,
    radius = jog * DimpleShare,
    center = center + Offset(cos(radians), sin(radians)) * (jog * DimpleReach),
  )
}
