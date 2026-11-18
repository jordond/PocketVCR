package com.pocketvcr.feature.deck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.feature.deck.ui.PlayerListTab
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.player_list_description
import com.pocketvcr.resources.player_list_key
import com.pocketvcr.ui.components.TransportBar
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

/**
 * The key that follows the transport keys in fullscreen's pill: the video that is playing, out of
 * the tape's, and the way into the list. The pill has no index keys.
 */
@Composable
internal fun RowScope.ListKey(
  tab: PlayerListTab,
  onClick: () -> Unit,
) {
  val description = stringResource(Res.string.player_list_description, tab.number, tab.of)
  Box(Modifier.width(Theme.borders.regular).height(Theme.sizes.controlSmall).background(Theme.colors.outline))
  Button(
    onClick = onClick,
    modifier = Modifier.semantics { contentDescription = description },
    variant = ButtonVariant.Outline,
    leadingIcon = Icons.TapeList,
    elevation = Theme.elevation.sm,
  ) {
    Text(stringResource(Res.string.player_list_key, tab.number, tab.of), maxLines = 1)
  }
}

@Preview
@Composable
private fun ListKeyPreview() {
  Theme {
    TransportBar(onCommand = {}, trailing = { ListKey(PlayerListTab(number = 3, of = 5), onClick = {}) })
  }
}
