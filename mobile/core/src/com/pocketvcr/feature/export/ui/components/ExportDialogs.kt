package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.feature.export.ui.ExportAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_cancel_body
import com.pocketvcr.resources.export_cancel_confirm
import com.pocketvcr.resources.export_cancel_keep
import com.pocketvcr.resources.export_cancel_title
import com.pocketvcr.resources.export_failed_busy
import com.pocketvcr.resources.export_failed_close
import com.pocketvcr.resources.export_failed_interrupted
import com.pocketvcr.resources.export_failed_no_space
import com.pocketvcr.resources.export_failed_retry
import com.pocketvcr.resources.export_failed_title
import com.pocketvcr.resources.export_failed_unknown
import com.pocketvcr.resources.export_failed_unreadable
import com.pocketvcr.resources.export_failed_unsupported
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/** The cancel question of the progress step, and the failure of the last step. */
@Composable
internal fun ExportDialogs(
  confirmCancel: Boolean,
  failure: MediaError?,
  dispatcher: Dispatcher<ExportAction>,
) {
  Dialog(
    visible = confirmCancel,
    onDismiss = dispatcher.rememberRelay(ExportAction.DismissCancel),
    title = stringResource(Res.string.export_cancel_title),
    body = stringResource(Res.string.export_cancel_body),
  ) {
    Button(
      text = Res.string.export_cancel_keep,
      onClick = dispatcher.rememberRelay(ExportAction.DismissCancel),
      variant = ButtonVariant.Outline,
    )
    Button(
      text = Res.string.export_cancel_confirm,
      onClick = dispatcher.rememberRelay(ExportAction.ConfirmCancel),
      variant = ButtonVariant.Danger,
    )
  }
  Dialog(
    visible = failure != null,
    onDismiss = dispatcher.rememberRelay(ExportAction.Back),
    title = stringResource(Res.string.export_failed_title),
    body = failure?.let { stringResource(it.reason()) },
  ) {
    Button(
      text = Res.string.export_failed_close,
      onClick = dispatcher.rememberRelay(ExportAction.Back),
      variant = ButtonVariant.Outline,
    )
    Button(
      text = Res.string.export_failed_retry,
      onClick = dispatcher.rememberRelay(ExportAction.Retry),
    )
  }
}

private fun MediaError.reason() =
  when (this) {
    MediaError.Unreadable -> Res.string.export_failed_unreadable
    MediaError.Unsupported -> Res.string.export_failed_unsupported
    MediaError.NoSpace -> Res.string.export_failed_no_space
    MediaError.Interrupted -> Res.string.export_failed_interrupted
    MediaError.Busy -> Res.string.export_failed_busy
    is MediaError.Unknown -> Res.string.export_failed_unknown
  }

private class ExportFailureProvider : PreviewParameterProvider<MediaError?> {
  override val values = sequenceOf(null, MediaError.NoSpace, MediaError.Interrupted)
}

/** With no failure it shows the cancel question. */
@Preview
@Composable
private fun ExportDialogsPreview(
  @PreviewParameter(ExportFailureProvider::class) failure: MediaError?,
) {
  Theme(ground = Ground.Night) {
    Box(Modifier.fillMaxSize().background(Theme.colors.ground)) {
      ExportDialogs(confirmCancel = failure == null, failure = failure, dispatcher = {})
    }
  }
}
