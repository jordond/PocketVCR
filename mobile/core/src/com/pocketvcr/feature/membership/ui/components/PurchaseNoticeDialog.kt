package com.pocketvcr.feature.membership.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.feature.membership.ui.body
import com.pocketvcr.feature.membership.ui.title
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.purchase_close
import com.pocketvcr.resources.purchase_ok
import com.pocketvcr.resources.purchase_try_again
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.ktx.rememberLast
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

/** What a purchase that did not end with the card says. */
@Composable
internal fun PurchaseNoticeDialog(
  purchase: Purchase,
  onClose: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val notice = (purchase as? Purchase.Notice)?.notice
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

private class PurchaseNoticeProvider : PreviewParameterProvider<PurchaseNotice> {
  override val values = PurchaseNotice.entries.asSequence()
}

@Preview
@Composable
private fun PurchaseNoticeDialogPreview(
  @PreviewParameter(PurchaseNoticeProvider::class) notice: PurchaseNotice,
) {
  Theme {
    PurchaseNoticeDialog(purchase = Purchase.Notice(notice), onClose = {}, onRetry = {})
  }
}
