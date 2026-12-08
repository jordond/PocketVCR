package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.input.PickCell
import com.pocketvcr.designsystem.kit.input.PickKind
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_leader
import com.pocketvcr.resources.export_tape_hiss
import com.pocketvcr.resources.export_watermark
import com.pocketvcr.resources.segment_members_only
import com.pocketvcr.ui.membership.MemberChip
import org.jetbrains.compose.resources.stringResource

// As many cells as the on-screen text's row, so a cell here is as wide as one there.
private const val Slots = 4

/**
 * Draws what else goes on the copy as cells that are filled while on. The tape leader and the tape hiss are turned on
 * and off. The watermark is shown only with [onWatermark], for a guest: it is always on and wears the member's chip, and a tap
 * asks about taking it off.
 */
@Composable
internal fun ExtrasPicker(
  leader: Boolean,
  onLeaderChange: (Boolean) -> Unit,
  hiss: Boolean,
  onHissChange: (Boolean) -> Unit,
  onWatermark: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    PickCell(
      label = stringResource(Res.string.export_leader),
      picked = leader,
      onClick = { onLeaderChange(!leader) },
      modifier = Modifier.weight(1f).fillMaxHeight(),
      kind = PickKind.Switch,
      maxLines = 2,
    ) { content ->
      Icon(Icons.Cassette, tint = content, size = Theme.sizes.iconSmall)
    }
    PickCell(
      label = stringResource(Res.string.export_tape_hiss),
      picked = hiss,
      onClick = { onHissChange(!hiss) },
      modifier = Modifier.weight(1f).fillMaxHeight(),
      kind = PickKind.Switch,
      maxLines = 2,
    ) { content ->
      Icon(Icons.Sound, tint = content, size = Theme.sizes.iconSmall)
    }
    if (onWatermark != null) {
      val name = stringResource(Res.string.export_watermark)
      Box(Modifier.weight(1f).fillMaxHeight()) {
        PickCell(
          label = name,
          picked = true,
          onClick = onWatermark,
          modifier = Modifier.fillMaxSize(),
          kind = PickKind.Button,
          said = stringResource(Res.string.segment_members_only, name),
          maxLines = 2,
        ) { content ->
          Icon(Icons.Watermark, tint = content, size = Theme.sizes.iconSmall)
        }
        MemberChip(Modifier.align(Alignment.TopEnd).padding(Theme.spacing.xxs))
      }
    }
    repeat(Slots - if (onWatermark != null) 3 else 2) { Spacer(Modifier.weight(1f)) }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ExtrasPickerPreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    ExtrasPicker(leader = false, onLeaderChange = {}, hiss = true, onHissChange = {}, onWatermark = {})
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ExtrasPickerMemberPreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    ExtrasPicker(leader = true, onLeaderChange = {}, hiss = false, onHissChange = {}, onWatermark = null)
  }
}
