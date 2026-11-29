package com.pocketvcr.ui.hardware.remote

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_zoom
import com.pocketvcr.resources.action_zoom_dead
import com.pocketvcr.resources.picture_tape_speed
import com.pocketvcr.resources.remote_date_description
import com.pocketvcr.resources.remote_date_key
import com.pocketvcr.resources.remote_date_label
import com.pocketvcr.resources.remote_display_description
import com.pocketvcr.resources.remote_display_key
import com.pocketvcr.resources.remote_display_label
import com.pocketvcr.resources.remote_zoom
import com.pocketvcr.ui.copy.osd
import com.pocketvcr.ui.hardware.HardwareKey
import com.pocketvcr.ui.hardware.KeyHoldEffect
import com.pocketvcr.ui.hardware.KeyHoldTracker
import com.pocketvcr.ui.hardware.KeyLight
import com.pocketvcr.ui.hardware.LocalHardwareSet
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val RepeatMillis = 120L

@Composable
internal fun RemoteStepRow(
  label: StringResource,
  less: StringResource,
  more: StringResource,
  enabled: Boolean,
  onStep: (up: Boolean) -> Unit,
  meter: @Composable () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(label, color = LocalHardwareSet.current.remote.label, style = Theme.typography.caption, maxLines = 1)
    Row(
      modifier = Modifier.height(Theme.sizes.touchTarget + Theme.elevation.sm),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StepKey(up = false, description = less, enabled = enabled, onStep = onStep)
      Box(
        modifier = Modifier.weight(1f).padding(bottom = Theme.elevation.sm).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
      ) {
        meter()
      }
      StepKey(up = true, description = more, enabled = enabled, onStep = onStep)
    }
  }
}

// Steps again and again while held, and the tap that ends the hold does not step once more.
@Composable
private fun StepKey(
  up: Boolean,
  description: StringResource,
  enabled: Boolean,
  onStep: (up: Boolean) -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val hold = remember { KeyHoldTracker() }
  var held by remember { mutableStateOf(false) }
  val step by rememberUpdatedState(onStep)
  KeyHoldEffect(interactionSource, hold) { held = it }
  LaunchedEffect(held, enabled) {
    while (held && enabled) {
      step(up)
      delay(RepeatMillis)
    }
  }

  HardwareKey(
    icon = if (up) Icons.Plus else Icons.Minus,
    contentDescription = stringResource(description),
    onClick = { if (!hold.consumeClick()) onStep(up) },
    modifier = Modifier.width(Theme.sizes.remoteStepKey).height(Theme.sizes.touchTarget + Theme.elevation.sm),
    enabled = enabled,
    skin = LocalHardwareSet.current.remote.stepKeys,
    interactionSource = interactionSource,
  )
}

@Composable
internal fun RemoteSpeedKeys(
  controls: RemoteControls,
  modifier: Modifier = Modifier,
  onPick: (TapeSpeed) -> Unit,
) {
  val description = stringResource(Res.string.picture_tape_speed)
  val skin = LocalHardwareSet.current.remote
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(Res.string.picture_tape_speed, color = skin.label, style = Theme.typography.caption, maxLines = 1)
    Row(
      modifier =
        Modifier
          .height(Theme.sizes.touchTarget + Theme.elevation.sm)
          .selectableGroup()
          .semantics { contentDescription = description },
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      TapeSpeed.entries.forEach { speed ->
        val chosen = speed == controls.tapeSpeed
        HardwareKey(
          text = stringResource(speed.osd),
          onClick = { onPick(speed) },
          modifier =
            Modifier.weight(1f).height(Theme.sizes.touchTarget + Theme.elevation.sm).semantics {
              selected =
                chosen
            },
          light = if (chosen) KeyLight.On else KeyLight.Off,
          latched = chosen,
          enabled = controls.enabled,
          skin = skin.speedKeys,
          // A key of any other role reports its `selected` as `checked` on Android. A picture
          // control's segment is a tab, and the remote's speed keys are read the same way.
          role = Role.Tab,
        )
      }
    }
  }
}

@Composable
internal fun RemoteStampKey(
  controls: RemoteControls,
  modifier: Modifier = Modifier,
  onToggle: () -> Unit,
) {
  val skin = LocalHardwareSet.current.remote
  val description = stringResource(Res.string.remote_date_description)
  val on = controls.dateStamp
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(Res.string.remote_date_label, color = skin.label, style = Theme.typography.caption, maxLines = 1)
    HardwareKey(
      text = stringResource(Res.string.remote_date_key),
      onClick = onToggle,
      modifier =
        Modifier.fillMaxWidth().height(Theme.sizes.touchTarget + Theme.elevation.sm).semantics {
          contentDescription = description
          toggleableState = ToggleableState(on)
        },
      light = if (on) KeyLight.On else KeyLight.Off,
      latched = on,
      enabled = controls.enabled,
      skin = skin.speedKeys,
      role = Role.Switch,
    )
  }
}

@Composable
internal fun RemoteDisplayKey(
  controls: RemoteControls,
  modifier: Modifier = Modifier,
  onToggle: () -> Unit,
) {
  val skin = LocalHardwareSet.current.remote
  val description = stringResource(Res.string.remote_display_description)
  val on = controls.displayAlways
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(Res.string.remote_display_label, color = skin.label, style = Theme.typography.caption, maxLines = 1)
    HardwareKey(
      text = stringResource(Res.string.remote_display_key),
      onClick = onToggle,
      modifier =
        Modifier.fillMaxWidth().height(Theme.sizes.touchTarget + Theme.elevation.sm).semantics {
          contentDescription = description
          toggleableState = ToggleableState(on)
        },
      light = if (on) KeyLight.On else KeyLight.Off,
      latched = on,
      enabled = controls.enabled,
      skin = skin.speedKeys,
      role = Role.Switch,
    )
  }
}

/**
 * Draws the ZOOM key, dead while there is nothing to fill the tube with: a press then only calls [onDead], so the
 * display can say so.
 */
@Composable
internal fun RemoteZoomKey(
  controls: RemoteControls,
  modifier: Modifier = Modifier,
  onDead: () -> Unit,
  onToggle: () -> Unit,
) {
  val skin = LocalHardwareSet.current.remote
  val dead = !controls.zoomLive
  val on = controls.zoom && !dead
  val description = stringResource(if (dead) Res.string.action_zoom_dead else Res.string.action_zoom)
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    // The key says the same word, so a screen reader is not read it twice.
    Text(
      text = Res.string.action_zoom,
      color = skin.label,
      style = Theme.typography.caption,
      maxLines = 1,
      modifier = Modifier.clearAndSetSemantics {},
    )
    HardwareKey(
      text = stringResource(Res.string.remote_zoom),
      onClick = onToggle,
      modifier =
        Modifier.fillMaxWidth().height(Theme.sizes.touchTarget + Theme.elevation.sm).semantics {
          contentDescription = description
          if (!dead) toggleableState = ToggleableState(on)
        },
      light = if (on) KeyLight.On else KeyLight.Off,
      latched = on,
      enabled = controls.enabled,
      skin = skin.speedKeys,
      dead = dead,
      onDead = onDead,
      role = if (dead) Role.Button else Role.Switch,
    )
  }
}
