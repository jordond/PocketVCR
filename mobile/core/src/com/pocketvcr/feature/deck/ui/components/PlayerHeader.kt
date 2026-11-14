package com.pocketvcr.feature.deck.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.pocketvcr.feature.deck.ui.PlayerAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_remote_close
import com.pocketvcr.resources.action_rename
import com.pocketvcr.resources.player_now_playing
import com.pocketvcr.ui.components.ExportTag
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/**
 * [exportFraction] is that of the export that is running, which need not be this tape's. While the
 * remote is out ([remoteOpen]) the button at the end puts it away. A [compact] header is the name
 * alone, for the column beside the television on a phone on its side.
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
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
      if (!compact) Tag(Res.string.player_now_playing)
      Text(
        text = name,
        style = if (compact) Theme.typography.cardTitle else Theme.typography.title,
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
      )
    }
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
