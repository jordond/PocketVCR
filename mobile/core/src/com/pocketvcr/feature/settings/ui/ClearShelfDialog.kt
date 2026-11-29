package com.pocketvcr.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.overlay.Dialog
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.settings_clear_shelf
import com.pocketvcr.resources.settings_clear_shelf_body
import com.pocketvcr.resources.settings_clear_shelf_keep
import com.pocketvcr.resources.settings_clear_shelf_title
import com.pocketvcr.ui.copy.title
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ClearShelfDialog(
  visible: Boolean,
  dispatcher: Dispatcher<SettingsAction>,
) {
  Dialog(
    visible = visible,
    onDismiss = dispatcher.rememberRelay(SettingsAction.KeepShelf),
    title = stringResource(Res.string.settings_clear_shelf_title),
    body = stringResource(Res.string.settings_clear_shelf_body),
  ) {
    Button(
      text = Res.string.settings_clear_shelf_keep,
      onClick = dispatcher.rememberRelay(SettingsAction.KeepShelf),
      variant = ButtonVariant.Outline,
    )
    Button(
      text = Res.string.settings_clear_shelf,
      onClick = dispatcher.rememberRelay(SettingsAction.ConfirmClearShelf),
      variant = ButtonVariant.Danger,
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun ClearShelfDialogPreview() {
  PreviewTheme { ClearShelfDialog(visible = true, dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun ClearShelfDialogLargeTextPreview() {
  PreviewTheme { ClearShelfDialog(visible = true, dispatcher = {}) }
}
