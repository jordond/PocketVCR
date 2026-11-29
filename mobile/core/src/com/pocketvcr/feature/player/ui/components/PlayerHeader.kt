package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.player.ui.PlayerAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_remote_close
import com.pocketvcr.resources.action_rename
import com.pocketvcr.ui.sleeve.ExportTag
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/**
 * [exportFraction] is of the export that is running, which need not be this tape's.
 */
@Composable
internal fun PlayerHeader(
  name: String,
  exportFraction: Float?,
  remoteOpen: Boolean,
  compact: Boolean,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = name,
      modifier = Modifier.weight(1f),
      style = if (compact) Theme.typography.cardTitle else Theme.typography.title,
      overflow = TextOverflow.Ellipsis,
      maxLines = 1,
    )
    if (exportFraction != null) {
      ExportTag(fraction = exportFraction, onClick = dispatcher.rememberRelay(PlayerAction.ExportProgress))
    }
    if (remoteOpen) {
      IconButton(
        icon = Icons.Close,
        contentDescription = stringResource(Res.string.action_remote_close),
        onClick = dispatcher.rememberRelay(PlayerAction.Remote(false)),
      )
    } else {
      IconButton(
        icon = Icons.Rename,
        contentDescription = stringResource(Res.string.action_rename),
        onClick = dispatcher.rememberRelay(PlayerAction.Rename),
      )
    }
  }
}

private class PreviewPlayerHeader(
  val name: String = "Summer at the lake, 1994",
  val exportFraction: Float? = null,
  val remoteOpen: Boolean = false,
  val compact: Boolean = false,
)

private class PlayerHeaderProvider : PreviewParameterProvider<PreviewPlayerHeader> {
  override val values =
    sequenceOf(
      PreviewPlayerHeader(),
      PreviewPlayerHeader(exportFraction = 0.4f),
      PreviewPlayerHeader(remoteOpen = true),
      PreviewPlayerHeader(compact = true),
      PreviewPlayerHeader(name = "The whole family at Grandma's eightieth birthday party, summer 1994"),
    )
}

@Composable
private fun PreviewHeader(header: PreviewPlayerHeader) {
  Box(Modifier.padding(Theme.spacing.md)) {
    PlayerHeader(
      name = header.name,
      exportFraction = header.exportFraction,
      remoteOpen = header.remoteOpen,
      compact = header.compact,
      dispatcher = {},
    )
  }
}

@Preview
@Composable
private fun PlayerHeaderPreview(
  @PreviewParameter(PlayerHeaderProvider::class) header: PreviewPlayerHeader,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) { PreviewHeader(header) }
}

@LargeTextPreview
@Composable
private fun PlayerHeaderLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) { PreviewHeader(PreviewPlayerHeader()) }
}
