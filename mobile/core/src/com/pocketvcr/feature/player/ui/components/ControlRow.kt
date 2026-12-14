package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.overlay.PanelAnchor
import com.pocketvcr.designsystem.kit.overlay.panelAnchor
import com.pocketvcr.designsystem.kit.overlay.rememberPanelAnchor
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalHoliday
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.player.ui.PlayerAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_picture_controls
import com.pocketvcr.resources.action_remote
import com.pocketvcr.resources.player_export
import com.pocketvcr.ui.hardware.remote.Remote
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

internal enum class ControlRowShape {
  Filled,

  Small,

  AtTheEnd,
}

@Composable
internal fun ControlRow(
  panel: DeckPanel,
  shape: ControlRowShape,
  controls: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  if (shape == ControlRowShape.AtTheEnd) {
    Row(
      modifier = modifier.fillMaxWidth().padding(end = Theme.elevation.sm),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm, Alignment.End),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      RemoteButton(panel, dispatcher)
      PictureControlsButton(panel, controls, dispatcher)
      ExportButton(panel, ButtonSize.Medium, dispatcher, Modifier.width(Theme.sizes.buttonMaxWidth))
    }
  } else {
    Row(
      modifier = modifier,
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ExportButton(
        panel = panel,
        size = if (shape == ControlRowShape.Small) ButtonSize.Small else ButtonSize.Medium,
        dispatcher = dispatcher,
        modifier = Modifier.weight(1f),
      )
      RemoteButton(panel, dispatcher)
      PictureControlsButton(panel, controls, dispatcher)
    }
  }
}

@Composable
internal fun ExportButton(
  panel: DeckPanel,
  size: ButtonSize,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  Button(
    text = Res.string.player_export,
    onClick = dispatcher.rememberRelay(PlayerAction.Export),
    modifier = modifier.fillMaxWidth(),
    size = size,
    enabled = panel.loaded,
  )
}

@Composable
internal fun RemoteButton(
  panel: DeckPanel,
  dispatcher: Dispatcher<PlayerAction>,
) {
  IconButton(
    icon = Icons.Remote,
    contentDescription = stringResource(Res.string.action_remote),
    onClick = dispatcher.rememberRelay(PlayerAction.Remote(true)),
    enabled = panel.loaded,
    elevation = overSnowElevation(),
  )
}

@Composable
internal fun PictureControlsButton(
  panel: DeckPanel,
  anchor: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
) {
  IconButton(
    icon = Icons.PictureControls,
    contentDescription = stringResource(Res.string.action_picture_controls),
    onClick = dispatcher.rememberRelay(PlayerAction.PictureControls(true)),
    modifier = Modifier.panelAnchor(anchor),
    enabled = panel.loaded,
    elevation = overSnowElevation(),
  )
}

/**
 * Raises the icon buttons onto their own surface while the holiday theme is on: the snowbank is paper, and the night
 * ground's paper outline and icon would vanish into it.
 */
@Composable
private fun overSnowElevation(): Dp = if (LocalHoliday.current) Theme.elevation.sm else Theme.elevation.none

private class ControlRowProvider : PreviewParameterProvider<ControlRowShape> {
  override val values = ControlRowShape.entries.asSequence()
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ControlRowPreview(
  @PreviewParameter(ControlRowProvider::class) shape: ControlRowShape,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    ControlRow(previewDeckPanel(), shape, rememberPanelAnchor(), dispatcher = {})
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ControlRowExportingPreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    ControlRow(previewDeckPanel(exportFraction = 0.4f), ControlRowShape.Filled, rememberPanelAnchor(), dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun ControlRowLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    ControlRow(previewDeckPanel(), ControlRowShape.Filled, rememberPanelAnchor(), dispatcher = {})
  }
}
