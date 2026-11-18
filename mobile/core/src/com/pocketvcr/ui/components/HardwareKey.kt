package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.rememberPressProgress
import com.pocketvcr.ui.theme.Theme

/** The light bar above a hardware key's icon. */
enum class KeyLight {
  Off,
  On,

  /** The deck is holding the key's mode, as in pause. */
  Blinking,
}

private const val SquareKeyCorner = 1f
private const val PianoKeyFoot = 5f

/** The outline of a key's cap. A piano key is square at the rear and round at the front. */
@Composable
internal fun KeyShape.outline(): Shape =
  when (this) {
    KeyShape.Soft -> {
      Theme.shapes.xs
    }
    KeyShape.Pill -> {
      Theme.shapes.pill
    }
    KeyShape.Square -> {
      RoundedCornerShape(SquareKeyCorner.dp)
    }
    KeyShape.Piano -> {
      RoundedCornerShape(
        topStart = 0.dp,
        topEnd = 0.dp,
        bottomEnd = PianoKeyFoot.dp,
        bottomStart = PianoKeyFoot.dp,
      )
    }
  }

/**
 * A key on the deck's front panel or on the remote. It is hardware, so it is drawn in
 * the hardware colours and not as a print button: a dark cap that sits proud of the panel on a lip
 * and travels down onto it when pressed.
 *
 * [latched] holds the key down without a touch, while its mode runs or while the deck has not
 * accepted it yet. [light] is the bar above the icon, or null for a key that has none. The key
 * takes its size from [modifier].
 *
 * A [dead] key has nothing to do. It is drawn flat on its lip with a dashed outline and the muted
 * ink, and it does not take [onClick]. With [onDead] it still takes a press, which only reports
 * itself (the remote's display says there is nothing to skip to) and gives no key travel; without
 * it a dead key takes none. A press is read from the lip to the top of the cap, so a key's touch
 * target is its [modifier] height: 48 dp for the remote's index and reset keys, 52 dp for the
 * deck's keys and the remote's step and speed keys.
 */
@Composable
fun HardwareKey(
  icon: ImageVector,
  contentDescription: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  light: KeyLight? = null,
  latched: Boolean = false,
  enabled: Boolean = true,
  iconModifier: Modifier = Modifier,
  skin: KeySkin = LocalKeySkin.current,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
  label: String? = null,
  dead: Boolean = false,
  onDead: (() -> Unit)? = null,
) {
  HardwareKey(
    onClick = onClick,
    modifier = modifier,
    light = light,
    latched = latched,
    enabled = enabled,
    dead = dead,
    onDead = onDead,
    skin = skin,
    interactionSource = interactionSource,
  ) {
    Icon(
      icon = icon,
      contentDescription = contentDescription,
      modifier = iconModifier,
      tint = if (enabled && !dead) skin.ink else skin.inkOff,
    )
    label?.let { KeyWord(it, skin, dead) }
  }
}

/** A hardware key that carries a word in place of an icon, as the remote's tape speed keys do. */
@Composable
fun HardwareKey(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  light: KeyLight? = null,
  latched: Boolean = false,
  enabled: Boolean = true,
  skin: KeySkin = LocalKeySkin.current,
  shape: Shape = skin.shape.outline(),
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
  label: String? = null,
  dead: Boolean = false,
  role: Role = Role.Button,
) {
  HardwareKey(
    onClick = onClick,
    modifier = modifier,
    light = light,
    latched = latched,
    enabled = enabled,
    dead = dead,
    skin = skin,
    shape = shape,
    interactionSource = interactionSource,
    role = role,
  ) {
    Text(
      text = text,
      color = if (enabled && !dead) skin.ink else skin.inkOff,
      style = Theme.typography.label,
      maxLines = 1,
    )
    label?.let { KeyWord(it, skin, dead) }
  }
}

/** The plain word under a key's mark, which says what the mark does. */
@Composable
private fun KeyWord(
  text: String,
  skin: KeySkin,
  dead: Boolean,
) {
  Text(
    text = text,
    color = if (dead) skin.inkOff else skin.ink,
    style = Theme.typography.caption,
    textAlign = TextAlign.Center,
    maxLines = 2,
  )
}

@Composable
private fun HardwareKey(
  onClick: () -> Unit,
  modifier: Modifier,
  light: KeyLight?,
  latched: Boolean,
  enabled: Boolean,
  dead: Boolean = false,
  onDead: (() -> Unit)? = null,
  skin: KeySkin,
  interactionSource: MutableInteractionSource,
  shape: Shape = skin.shape.outline(),
  role: Role = Role.Button,
  content: @Composable () -> Unit,
) {
  val focused by interactionSource.collectIsFocusedAsState()
  // A dead key sits flat on its lip, as a key held down does, and has a dashed outline, so that it
  // is not read as a live key that has only been dimmed.
  val press = rememberPressProgress(interactionSource, latched || dead)
  // The lip is as deep as the Rental's whatever the travel, so every set's keys are the same height.
  val lip = Theme.elevation.sm
  val travel = lip * skin.travel.coerceAtMost(1f)
  val blink = if (light == KeyLight.Blinking) rememberPausedBlink() else null

  Column(
    modifier =
      modifier
        // Before the lip's padding, so that the lip is part of what a finger can hit.
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          enabled = takesPress(enabled, dead, hasOnDead = onDead != null),
          role = role,
          onClick = if (dead) onDead ?: {} else onClick,
        ).padding(bottom = lip)
        .drawBehind {
          val under = shape.createOutline(size, layoutDirection, this)
          translate(top = lip.toPx()) { drawOutline(under, skin.lip) }
        }.graphicsLayer { translationY = travel.toPx() * press.value }
        .drawBehind {
          val cap = shape.createOutline(size, layoutDirection, this)
          drawOutline(cap, lerp(skin.cap, skin.capPressed, press.value.coerceIn(0f, 1f)))
        }.then(
          if (dead) {
            Modifier.dashedOutline(
              Theme.borders.thin,
              Theme.sizes.dashLength,
              if (focused) Theme.colors.focusRing else skin.inkOff,
              shape,
            )
          } else {
            Modifier.border(
              width = Theme.borders.thin,
              color = if (focused) Theme.colors.focusRing else skin.outline,
              shape = shape,
            )
          },
        ),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (light != null) {
      Spacer(
        Modifier
          .size(width = Theme.sizes.hardwareKeyLight, height = Theme.borders.regular)
          .graphicsLayer { alpha = blink?.invoke() ?: 1f }
          .background(
            color = if (light == KeyLight.Off || !enabled || dead) skin.lightOff else skin.lightOn,
            shape = Theme.shapes.pill,
          ),
      )
    }
    content()
  }
}

/** Whether a key takes a press: a dead key takes one only to report itself, when it has somewhere to report it. */
internal fun takesPress(
  enabled: Boolean,
  dead: Boolean,
  hasOnDead: Boolean,
): Boolean = enabled && (!dead || hasOnDead)

/** A dashed line round [shape]: what a key that does nothing is drawn with. */
private fun Modifier.dashedOutline(
  width: Dp,
  dash: Dp,
  color: Color,
  shape: Shape,
): Modifier =
  drawWithContent {
    drawContent()
    val stroke =
      Stroke(width = width.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), dash.toPx())))
    drawOutline(shape.createOutline(size, layoutDirection, this), color, style = stroke)
  }

private class PreviewKey(
  val light: KeyLight? = null,
  val latched: Boolean = false,
  val enabled: Boolean = true,
  val label: String? = null,
  val dead: Boolean = false,
)

private class HardwareKeyProvider : PreviewParameterProvider<PreviewKey> {
  override val values =
    sequenceOf(
      PreviewKey(),
      PreviewKey(light = KeyLight.Off),
      PreviewKey(light = KeyLight.On, latched = true),
      PreviewKey(light = KeyLight.Blinking, latched = true),
      PreviewKey(light = KeyLight.Off, latched = true),
      PreviewKey(light = KeyLight.Off, enabled = false),
      PreviewKey(label = "Play"),
      PreviewKey(label = "Play", dead = true),
    )
}

@Preview
@Composable
private fun HardwareKeyPreview(
  @PreviewParameter(HardwareKeyProvider::class) key: PreviewKey,
) {
  Theme {
    Box(Modifier.background(HardwareColors.deckFace).padding(Theme.spacing.md)) {
      HardwareKey(
        icon = Icons.Play,
        contentDescription = "Play",
        onClick = {},
        modifier = Modifier.size(Theme.sizes.deckKeyRow),
        light = key.light,
        latched = key.latched,
        enabled = key.enabled,
        label = key.label,
        dead = key.dead,
      )
    }
  }
}
