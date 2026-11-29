package com.pocketvcr.ui.hardware.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.remote_index_back
import com.pocketvcr.resources.remote_index_back_dead
import com.pocketvcr.resources.remote_index_forward
import com.pocketvcr.resources.remote_index_forward_dead
import com.pocketvcr.resources.remote_index_label
import com.pocketvcr.resources.remote_index_label_one
import com.pocketvcr.resources.remote_reset
import com.pocketvcr.ui.hardware.HardwareKey
import com.pocketvcr.ui.hardware.KeyShape
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.outline
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Draws the index keys with their word, and reset. On a tape of one the index keys are dead, not hidden, the word
 * says why, and a tap reports itself through [onIndexDead]. The row grows at a large text size, so the word is never
 * cut short.
 */
@Composable
internal fun RemoteFoot(
  controls: RemoteControls,
  onIndex: (forward: Boolean) -> Unit,
  onIndexDead: () -> Unit,
  onReset: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val skin = LocalHardwareSet.current.remote
  val dead = !controls.indexLive
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.Top,
  ) {
    IndexKey(forward = false, dead = dead, enabled = controls.enabled, onIndex = onIndex, onDead = onIndexDead)
    IndexKey(forward = true, dead = dead, enabled = controls.enabled, onIndex = onIndex, onDead = onIndexDead)
    Text(
      text = if (dead) Res.string.remote_index_label_one else Res.string.remote_index_label,
      color = skin.label,
      style = Theme.typography.caption,
      modifier =
        Modifier
          .weight(1f)
          .align(Alignment.CenterVertically)
          .padding(bottom = Theme.elevation.sm)
          // The keys say the same, so a screen reader is not read it twice.
          .clearAndSetSemantics {},
    )
    HardwareKey(
      text = stringResource(Res.string.remote_reset),
      onClick = onReset,
      modifier = Modifier.size(Theme.sizes.remoteStepKey + Theme.spacing.xs, Theme.sizes.touchTarget),
      enabled = controls.enabled,
      skin = skin.resetKeys,
      // The Rental's soft keys have a pill for reset, and every other set's reset is cut like its keys.
      shape = if (skin.resetKeys.shape == KeyShape.Soft) Theme.shapes.pill else skin.resetKeys.shape.outline(),
    )
  }
}

@Composable
private fun IndexKey(
  forward: Boolean,
  dead: Boolean,
  enabled: Boolean,
  onIndex: (forward: Boolean) -> Unit,
  onDead: () -> Unit,
) {
  val description: StringResource =
    when {
      forward && dead -> Res.string.remote_index_forward_dead
      forward -> Res.string.remote_index_forward
      dead -> Res.string.remote_index_back_dead
      else -> Res.string.remote_index_back
    }
  HardwareKey(
    icon = if (forward) Icons.IndexForward else Icons.IndexBack,
    contentDescription = stringResource(description),
    onClick = { onIndex(forward) },
    modifier = Modifier.size(Theme.sizes.remoteIndexKey, Theme.sizes.touchTarget),
    enabled = enabled,
    skin = LocalHardwareSet.current.remote.stepKeys,
    dead = dead,
    onDead = onDead,
  )
}

/**
 * Gives the number the remote's display shows for the index keys, or null on a tape of one, where it shows that there
 * is none.
 */
internal val RemoteControls.indexReading: Int?
  get() = indexNumber.takeIf { indexLive }
