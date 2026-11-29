package com.pocketvcr.ui.hardware.deck

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_eject
import com.pocketvcr.ui.hardware.DeckSkin
import com.pocketvcr.ui.hardware.HardwareKey
import com.pocketvcr.ui.hardware.KeyHoldEffect
import com.pocketvcr.ui.hardware.KeyHoldTracker
import com.pocketvcr.ui.hardware.KeyLight
import com.pocketvcr.ui.hardware.KeySkin
import org.jetbrains.compose.resources.stringResource

private const val WindKeyWeight = 50f
private const val PlayKeyWeight = 74f
private const val EjectKeyWeight = 44f

/**
 * [pending] is a key the deck has not accepted yet. An [active] play key that is not [playing] is paused, so its light
 * blinks. A press that became a hold reports to [onHold] and not also to [onCommand].
 */
@Immutable
internal data class DeckKeys(
  val onCommand: (TransportButton) -> Unit,
  val onEject: () -> Unit,
  val active: TransportButton? = null,
  val pending: TransportButton? = null,
  val playing: Boolean = false,
  val enabled: Boolean = true,
  val onHold: (button: TransportButton, held: Boolean) -> Unit = { _, _ -> },
)

@Composable
internal fun RowScope.DeckTransportKeys(
  keys: DeckKeys,
  skin: DeckSkin,
) {
  if (skin.jogWheel) {
    DeckKey(
      button = TransportButton.PlayPause,
      keys = keys,
      skin = skin.playKeys,
      modifier = Modifier.weight(PlayKeyWeight).fillMaxHeight(),
    )
    DeckJogWheel(keys, skin, Modifier.weight(WindKeyWeight * 2).fillMaxHeight())
  } else {
    WindAndPlayKeys(keys, skin)
  }
  HardwareKey(
    icon = Icons.Eject,
    contentDescription = stringResource(Res.string.action_eject),
    onClick = keys.onEject,
    modifier = Modifier.weight(EjectKeyWeight).fillMaxHeight(),
  )
}

@Composable
private fun RowScope.WindAndPlayKeys(
  keys: DeckKeys,
  skin: DeckSkin,
) {
  TransportButton.entries.forEach { button ->
    DeckKey(
      button = button,
      keys = keys,
      skin = if (button == TransportButton.PlayPause) skin.playKeys else skin.keys,
      modifier =
        Modifier
          .weight(if (button == TransportButton.PlayPause) PlayKeyWeight else WindKeyWeight)
          .fillMaxHeight(),
    )
  }
}

@Composable
private fun DeckKey(
  button: TransportButton,
  keys: DeckKeys,
  skin: KeySkin,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val hold = remember { KeyHoldTracker() }
  if (button.holdable) {
    KeyHoldEffect(interactionSource, hold) { held -> keys.onHold(button, held) }
  }
  val active = button == keys.active
  val running = active && keys.enabled

  HardwareKey(
    icon = button.icon(keys.playing),
    contentDescription = stringResource(button.label(keys.playing)),
    onClick = { if (!hold.consumeClick()) keys.onCommand(button) },
    modifier = modifier.testTag(button.testTag).semantics { selected = active },
    light =
      when {
        !active -> KeyLight.Off
        button == TransportButton.PlayPause && !keys.playing -> KeyLight.Blinking
        else -> KeyLight.On
      },
    latched = active || button == keys.pending,
    enabled = keys.enabled,
    iconModifier = if (running && button.holdable) runningIconMotion(button, keys.playing) else Modifier,
    skin = skin,
    interactionSource = interactionSource,
  )
}
