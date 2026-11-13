package app.bekindrewind.feature.deck.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.bekindrewind.feature.deck.ui.PlayerAction
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_picture_controls
import app.bekindrewind.resources.action_rename
import app.bekindrewind.resources.player_now_playing
import app.bekindrewind.ui.components.ExportTag
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.kit.Tag
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/** [exportFraction] is that of the export that is running, which need not be this tape's. */
@Composable
internal fun PlayerHeader(
  name: String,
  exportFraction: Float?,
  loaded: Boolean,
  dispatcher: Dispatcher<PlayerAction>,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
      Tag(Res.string.player_now_playing)
      Text(
        text = name,
        style = Theme.typography.title,
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
      )
    }
    if (exportFraction != null) {
      ExportTag(fraction = exportFraction, onClick = dispatcher.rememberRelay(PlayerAction.ExportProgress))
    }
    IconButton(
      icon = Icons.Rename,
      contentDescription = stringResource(Res.string.action_rename),
      onClick = dispatcher.rememberRelay(PlayerAction.Rename),
    )
    IconButton(
      icon = Icons.PictureControls,
      contentDescription = stringResource(Res.string.action_picture_controls),
      onClick = dispatcher.rememberRelay(PlayerAction.PictureControls(true)),
      enabled = loaded,
    )
  }
}
