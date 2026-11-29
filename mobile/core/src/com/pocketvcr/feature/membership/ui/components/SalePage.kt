package com.pocketvcr.feature.membership.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.layout.LippedFootStrip
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.domain.PurchaseState
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.previewPrice
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_title
import com.pocketvcr.ui.print.BackButton
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay

@Composable
internal fun SalePage(
  offer: ItemOffer,
  copy: SaleCopy,
  purchase: PurchaseState,
  checkingHold: Boolean,
  dispatcher: Dispatcher<SaleAction>,
  modifier: Modifier = Modifier,
  headerEnd: @Composable () -> Unit = {},
  content: @Composable ColumnScope.() -> Unit,
) {
  GroundSurface(Ground.Till, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
      Column(
        modifier =
          Modifier
            .weight(1f)
            .scrollUnderBars(
              rememberScrollState(),
              if (offer == ItemOffer.Owned) WindowInsetsSides.Vertical else WindowInsetsSides.Top,
            ).padding(horizontal = Theme.spacing.screenSide)
            .padding(vertical = Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        Row(
          Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BackButton(onClick = dispatcher.rememberRelay(SaleAction.Back), enabled = offer != ItemOffer.Buying)
          headerEnd()
        }
        content()
      }
      // Once the item is owned there is nothing to buy, so there is no counter.
      if (offer != ItemOffer.Owned) {
        LippedFootStrip {
          SaleFooter(
            offer = offer,
            copy = copy,
            checkingHold = checkingHold,
            onBuy = dispatcher.rememberRelay(SaleAction.Buy),
            onCheckHold = dispatcher.rememberRelay(SaleAction.CheckHold),
            onRetry = dispatcher.rememberRelay(SaleAction.RetryPrice),
            modifier = Modifier.safePadding(WindowInsetsSides.Horizontal).padding(vertical = Theme.spacing.md),
          )
        }
      }
    }
  }
  PurchaseNoticeDialog(
    purchase = purchase,
    onClose = dispatcher.rememberRelay(SaleAction.DismissNotice),
    onRetry = dispatcher.rememberRelay(SaleAction.BuyAgain),
  )
}

private class SalePageProvider : PreviewParameterProvider<ItemOffer> {
  override val values = sequenceOf(ItemOffer.Buy(previewPrice()), ItemOffer.Buying, ItemOffer.Owned)
}

@Composable
private fun SalePageOf(offer: ItemOffer) {
  PreviewTheme(Ground.Till) {
    SalePage(
      offer = offer,
      copy = SaleCopy.Card,
      purchase = PurchaseState.Idle,
      checkingHold = false,
      dispatcher = {},
    ) {
      Text(Res.string.card_title, style = Theme.typography.screenTitle)
    }
  }
}

@WindowPreviews
@Composable
private fun SalePagePreview(
  @PreviewParameter(SalePageProvider::class) offer: ItemOffer,
) {
  SalePageOf(offer)
}

@LargeTextPreview
@Composable
private fun SalePageLargeTextPreview() {
  SalePageOf(ItemOffer.Buy(previewPrice()))
}
