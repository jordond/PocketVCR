package com.pocketvcr.feature.membership.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.overlay.Dialog
import com.pocketvcr.designsystem.motion.rememberLast
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.feature.membership.domain.PurchaseState
import com.pocketvcr.feature.membership.ui.body
import com.pocketvcr.feature.membership.ui.title
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.purchase_close
import com.pocketvcr.resources.purchase_ok
import com.pocketvcr.resources.purchase_try_again
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PurchaseNoticeDialog(
  purchase: PurchaseState,
  onClose: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val notice = (purchase as? PurchaseState.Notice)?.notice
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

private class PurchaseNoticeDialogProvider : PreviewParameterProvider<PurchaseNotice> {
  override val values = PurchaseNotice.entries.asSequence()
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun PurchaseNoticeDialogPreview(
  @PreviewParameter(PurchaseNoticeDialogProvider::class) notice: PurchaseNotice,
) {
  PreviewTheme { PurchaseNoticeDialog(purchase = PurchaseState.Notice(notice), onClose = {}, onRetry = {}) }
}

@LargeTextPreview
@Composable
private fun PurchaseNoticeDialogLargeTextPreview() {
  PreviewTheme {
    PurchaseNoticeDialog(purchase = PurchaseState.Notice(PurchaseNotice.entries.first()), onClose = {}, onRetry = {})
  }
}
