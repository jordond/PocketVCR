package com.pocketvcr.feature.player.ui.components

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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.player.ui.PlayerListTab
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.player_list_description
import com.pocketvcr.resources.player_list_key
import com.pocketvcr.ui.hardware.deck.TransportBar
import org.jetbrains.compose.resources.stringResource

/**
 * Fullscreen's pill has no index keys, so this key follows its transport keys.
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

private class ListKeyProvider : PreviewParameterProvider<PlayerListTab> {
  override val values = sequenceOf(PlayerListTab(number = 3, of = 5), PlayerListTab(number = 12, of = 12))
}

@Preview
@Composable
private fun ListKeyPreview(
  @PreviewParameter(ListKeyProvider::class) tab: PlayerListTab,
) {
  PreviewTheme(fillWindow = false) { TransportBar(onCommand = {}, trailing = { ListKey(tab, onClick = {}) }) }
}

@LargeTextPreview
@Composable
private fun ListKeyLargeTextPreview() {
  PreviewTheme {
    TransportBar(onCommand = {}, trailing = { ListKey(PlayerListTab(number = 3, of = 5), onClick = {}) })
  }
}
