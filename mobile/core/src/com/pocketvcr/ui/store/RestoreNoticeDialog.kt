package com.pocketvcr.ui.store

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.membership.RestoreNotice
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.overlay.Dialog
import com.pocketvcr.designsystem.motion.rememberLast
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.purchase_close
import com.pocketvcr.resources.purchase_ok
import com.pocketvcr.resources.purchase_try_again
import com.pocketvcr.resources.restore_failed_network
import com.pocketvcr.resources.restore_failed_not_allowed
import com.pocketvcr.resources.restore_failed_store
import com.pocketvcr.resources.restore_failed_title
import com.pocketvcr.resources.restore_failed_unavailable
import com.pocketvcr.resources.restore_nothing_body
import com.pocketvcr.resources.restore_nothing_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val RestoreNotice.retry: Boolean
  get() =
    when (this) {
      RestoreNotice.NothingToRestore -> false
      is RestoreNotice.Failed -> failure == BillingFailure.Network || failure == BillingFailure.Store
    }

private val RestoreNotice.title: StringResource
  get() =
    when (this) {
      RestoreNotice.NothingToRestore -> Res.string.restore_nothing_title
      is RestoreNotice.Failed -> Res.string.restore_failed_title
    }

private val RestoreNotice.body: StringResource
  get() =
    when (this) {
      RestoreNotice.NothingToRestore -> {
        Res.string.restore_nothing_body
      }
      is RestoreNotice.Failed -> {
        when (failure) {
          BillingFailure.Network -> Res.string.restore_failed_network
          BillingFailure.NotAllowed -> Res.string.restore_failed_not_allowed
          BillingFailure.Store -> Res.string.restore_failed_store
          BillingFailure.Unavailable -> Res.string.restore_failed_unavailable
        }
      }
    }

@Composable
internal fun RestoreNoticeDialog(
  notice: RestoreNotice?,
  onClose: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // The dialog fades out after the notice is cleared, and keeps its words while it does.
  val shown = rememberLast(notice) ?: return
  Dialog(
    visible = notice != null,
    onDismiss = onClose,
    title = stringResource(shown.title),
    modifier = modifier,
    body = stringResource(shown.body),
  ) {
    if (shown.retry) {
      Button(Res.string.purchase_close, onClick = onClose, variant = ButtonVariant.Outline, size = ButtonSize.Small)
      Button(Res.string.purchase_try_again, onClick = onRetry, size = ButtonSize.Small)
    } else {
      Button(Res.string.purchase_ok, onClick = onClose, size = ButtonSize.Small)
    }
  }
}

private class RestoreNoticeDialogProvider : PreviewParameterProvider<RestoreNotice> {
  override val values =
    sequenceOf(RestoreNotice.NothingToRestore) + BillingFailure.entries.asSequence().map { RestoreNotice.Failed(it) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun RestoreNoticeDialogPreview(
  @PreviewParameter(RestoreNoticeDialogProvider::class) notice: RestoreNotice,
) {
  PreviewTheme(ground = Ground.Till) {
    RestoreNoticeDialog(notice = notice, onClose = {}, onRetry = {})
  }
}

@LargeTextPreview
@Composable
private fun RestoreNoticeDialogLargeTextPreview() {
  PreviewTheme(ground = Ground.Till) {
    RestoreNoticeDialog(notice = RestoreNotice.Failed(BillingFailure.Network), onClose = {}, onRetry = {})
  }
}
