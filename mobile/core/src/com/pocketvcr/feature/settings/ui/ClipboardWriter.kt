package com.pocketvcr.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import com.pocketvcr.core.platform.clipboard.setText
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

internal class ClipboardWriter(
  private val clipboard: Clipboard,
  private val snackbars: SnackbarHostState,
) {
  suspend fun copy(
    text: String,
    confirmation: StringResource,
  ) {
    clipboard.setText(text)
    snackbars.show(SnackbarMessage(text = getString(confirmation)))
  }
}

@Composable
internal fun rememberClipboardWriter(snackbars: SnackbarHostState): ClipboardWriter {
  val clipboard = LocalClipboard.current
  return remember(clipboard, snackbars) { ClipboardWriter(clipboard, snackbars) }
}
