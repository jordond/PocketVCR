package com.pocketvcr.feature.player.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.player_display

@Composable
internal fun FullscreenDisplayKey(
  on: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Button(
    text = Res.string.player_display,
    onClick = onClick,
    modifier = modifier.semantics { selected = on },
    variant = if (on) ButtonVariant.Highlight else ButtonVariant.Primary,
    size = ButtonSize.Small,
  )
}

private class FullscreenDisplayKeyProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(false, true)
}

@Preview
@Composable
private fun FullscreenDisplayKeyPreview(
  @PreviewParameter(FullscreenDisplayKeyProvider::class) on: Boolean,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Screen) { FullscreenDisplayKey(on = on, onClick = {}) }
}

@LargeTextPreview
@Composable
private fun FullscreenDisplayKeyLargeTextPreview() {
  PreviewTheme(ground = Ground.Screen) {
    FullscreenDisplayKey(on = true, onClick = {})
  }
}
