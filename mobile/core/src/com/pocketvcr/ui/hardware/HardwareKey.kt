package com.pocketvcr.ui.hardware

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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.dashedOutline
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.deck.rememberPausedBlink

internal enum class KeyLight {
  Off,
  On,

  // Shows a mode the deck is holding, as pause.
  Blinking,
}

private const val SquareKeyCorner = 1f
private const val PianoKeyFoot = 5f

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
 * Draws a key that takes its size from [modifier]. [latched] holds it down without a touch, while its mode runs or
 * until the deck accepts it. A [dead] key has nothing to do and skips [onClick]: with [onDead] it still takes a press
 * that only reports itself, and without it takes none. The touch target is the [modifier] height, from the lip to the
 * top of the cap: 48 dp for the remote's index and reset keys, 52 dp for the deck's keys and the remote's step and
 * speed keys.
 */
@Composable
internal fun HardwareKey(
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

@Composable
internal fun HardwareKey(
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
  onDead: (() -> Unit)? = null,
  role: Role = Role.Button,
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
  // A dead key sits flat on its lip with a dashed outline, so it does not read as a live key that is only dimmed.
  val press = rememberPressProgress(interactionSource, latched || dead)
  // The lip is as deep as the Rental's whatever the travel, so every set's keys are the same height.
  val lip = Theme.elevation.sm
  val travel = lip * skin.travel.coerceAtMost(1f)
  val blink = if (light == KeyLight.Blinking) rememberPausedBlink() else null

  Column(
    modifier =
      modifier
        // Before the lip's padding, so the lip is part of what a finger can hit.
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
          drawOutline(cap, lerp(skin.cap, if (dead) skin.capDead else skin.capPressed, press.value.coerceIn(0f, 1f)))
        }.then(
          if (dead) {
            Modifier.dashedOutline(
              width = Theme.borders.thin,
              color = if (focused) Theme.colors.focusRing else skin.inkOff,
              shape = shape,
              dash = Theme.sizes.dashLength,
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

internal fun takesPress(
  enabled: Boolean,
  dead: Boolean,
  hasOnDead: Boolean,
): Boolean = enabled && (!dead || hasOnDead)

private class PreviewHardwareKey(
  val light: KeyLight? = null,
  val latched: Boolean = false,
  val enabled: Boolean = true,
  val label: String? = null,
  val dead: Boolean = false,
  val text: String? = null,
  val style: DeckStyle = DeckStyle.Rental,
)

private class HardwareKeyProvider : PreviewParameterProvider<PreviewHardwareKey> {
  override val values =
    sequenceOf(
      PreviewHardwareKey(),
      PreviewHardwareKey(light = KeyLight.Off),
      PreviewHardwareKey(light = KeyLight.On, latched = true),
      PreviewHardwareKey(light = KeyLight.Blinking, latched = true),
      PreviewHardwareKey(light = KeyLight.Off, latched = true),
      PreviewHardwareKey(light = KeyLight.Off, enabled = false),
      PreviewHardwareKey(label = "Play"),
      PreviewHardwareKey(label = "Fast forward"),
      PreviewHardwareKey(label = "Play", dead = true),
      PreviewHardwareKey(text = "SP", light = KeyLight.On, latched = true),
    ) + DeckStyle.entries.asSequence().map { PreviewHardwareKey(light = KeyLight.On, style = it) }
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun HardwareKeyPreview(
  @PreviewParameter(HardwareKeyProvider::class) key: PreviewHardwareKey,
) {
  PreviewTheme(fillWindow = false) { PreviewHardwareKeyView(key) }
}

@LargeTextPreview
@Composable
private fun HardwareKeyLargeTextPreview() {
  PreviewTheme(fillWindow = false) { PreviewHardwareKeyView(PreviewHardwareKey(label = "Fast forward")) }
}

@Composable
private fun PreviewHardwareKeyView(key: PreviewHardwareKey) {
  val skin = key.style.hardware.deck.keys
  Box(Modifier.background(key.style.hardware.deck.face).padding(Theme.spacing.md)) {
    if (key.text != null) {
      HardwareKey(
        text = key.text,
        onClick = {},
        modifier = Modifier.size(Theme.sizes.deckKeyRow),
        light = key.light,
        latched = key.latched,
        enabled = key.enabled,
        skin = skin,
        dead = key.dead,
      )
    } else {
      HardwareKey(
        icon = Icons.Play,
        contentDescription = "Play",
        onClick = {},
        modifier = Modifier.size(Theme.sizes.deckKeyRow),
        light = key.light,
        latched = key.latched,
        enabled = key.enabled,
        skin = skin,
        label = key.label,
        dead = key.dead,
      )
    }
  }
}
