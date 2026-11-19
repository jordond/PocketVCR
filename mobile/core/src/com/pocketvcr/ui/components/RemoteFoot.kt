package com.pocketvcr.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.remote_index_back
import com.pocketvcr.resources.remote_index_back_dead
import com.pocketvcr.resources.remote_index_forward
import com.pocketvcr.resources.remote_index_forward_dead
import com.pocketvcr.resources.remote_index_label
import com.pocketvcr.resources.remote_index_label_one
import com.pocketvcr.resources.remote_reset
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The remote's foot: the two index keys and their word at the start, and reset at the end.
 * On a tape of one the index keys are dead, not hidden, and the word says why; a tap on a dead key
 * reports itself through [onIndexDead] and moves nothing. The word takes the room the keys leave and
 * wraps, and the row grows to hold it at a large text size, so a word is never cut short. The keys
 * and reset stay at the top of the row. A screen reader has the keys' descriptions, which say the
 * same as the word.
 */
@Composable
internal fun RemoteFoot(
  controls: RemoteControls,
  onIndex: (forward: Boolean) -> Unit,
  onIndexDead: () -> Unit,
  onReset: () -> Unit,
) {
  val skin = LocalHardwareSet.current.remote
  val dead = !controls.indexLive
  Row(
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
          .clearAndSetSemantics {},
    )
    HardwareKey(
      text = stringResource(Res.string.remote_reset),
      onClick = onReset,
      modifier = Modifier.size(Theme.sizes.remoteStepKey + Theme.spacing.xs, Theme.sizes.touchTarget),
      enabled = controls.enabled,
      skin = skin.resetKeys,
      // The Rental's soft keys have a pill for reset; every other set's reset is cut like its keys.
      shape = if (skin.resetKeys.shape == KeyShape.Soft) Theme.shapes.pill else skin.resetKeys.shape.outline(),
    )
  }
}

/** An index key. Dead, it is flat on its lip with a dashed outline, and a screen reader is told it has nothing to skip to. */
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

/** The number the remote's display shows for the index keys, or null where it shows that there is none: a tape of one. */
internal val RemoteControls.indexReading: Int?
  get() = indexNumber.takeIf { indexLive }
