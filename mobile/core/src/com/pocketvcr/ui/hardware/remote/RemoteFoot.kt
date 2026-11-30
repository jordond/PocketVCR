package com.pocketvcr.ui.hardware.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import com.pocketvcr.resources.remote_index_forward
import com.pocketvcr.resources.remote_index_label
import com.pocketvcr.resources.remote_reset
import com.pocketvcr.ui.hardware.HardwareKey
import com.pocketvcr.ui.hardware.KeyShape
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.outline
import org.jetbrains.compose.resources.stringResource

/**
 * Draws the index keys with their word, and reset. A tape of one has nothing to skip to, so the index keys and their
 * word are left out and reset keeps its place at the end.
 */
@Composable
internal fun RemoteFoot(
  controls: RemoteControls,
  onIndex: (forward: Boolean) -> Unit,
  onReset: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val skin = LocalHardwareSet.current.remote
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.Top,
  ) {
    if (controls.indexLive) {
      IndexKey(forward = false, enabled = controls.enabled, onIndex = onIndex)
      IndexKey(forward = true, enabled = controls.enabled, onIndex = onIndex)
      Text(
        text = Res.string.remote_index_label,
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
    } else {
      Spacer(Modifier.weight(1f))
    }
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
  enabled: Boolean,
  onIndex: (forward: Boolean) -> Unit,
) {
  HardwareKey(
    icon = if (forward) Icons.IndexForward else Icons.IndexBack,
    contentDescription =
      stringResource(if (forward) Res.string.remote_index_forward else Res.string.remote_index_back),
    onClick = { onIndex(forward) },
    modifier = Modifier.size(Theme.sizes.remoteIndexKey, Theme.sizes.touchTarget),
    enabled = enabled,
    skin = LocalHardwareSet.current.remote.stepKeys,
  )
}
