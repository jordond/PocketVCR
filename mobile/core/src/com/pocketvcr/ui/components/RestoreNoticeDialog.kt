package com.pocketvcr.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.membership.RestoreNotice
import com.pocketvcr.core.platform.billing.BillingFailure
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
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.ktx.rememberLast
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Whether asking the store again could end differently. */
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

/** What a restore that did not bring the card back says, in the store and in Settings alike. */
@Composable
fun RestoreNoticeDialog(
  notice: RestoreNotice?,
  onClose: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // The dialog fades out after the notice is cleared, and it keeps its words while it does.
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

private class RestoreNoticeProvider : PreviewParameterProvider<RestoreNotice> {
  override val values =
    sequenceOf(
      RestoreNotice.NothingToRestore,
      RestoreNotice.Failed(BillingFailure.Network),
    )
}

@Preview
@Composable
private fun RestoreNoticeDialogPreview(
  @PreviewParameter(RestoreNoticeProvider::class) notice: RestoreNotice,
) {
  Theme {
    RestoreNoticeDialog(notice = notice, onClose = {}, onRetry = {})
  }
}
