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
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.CounterFoot
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

/**
 * A page that sells one item, on the Till ground: the way back with [headerEnd] beside it, the
 * page's own [content], which scrolls, and the buy button held at the foot on the shop's counter
 *. The card's page, a pack's and Own the Store's are each one of these.
 */
@Composable
internal fun SalePage(
  offer: Offer,
  copy: SaleCopy,
  purchase: Purchase,
  checkingHold: Boolean,
  dispatcher: Dispatcher<SaleAction>,
  modifier: Modifier = Modifier,
  headerEnd: @Composable () -> Unit = {},
  content: @Composable ColumnScope.() -> Unit,
) {
  Ground(Ground.Till, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
      Column(
        modifier =
          Modifier
            .weight(1f)
            .scrollUnderBars(
              rememberScrollState(),
              if (offer == Offer.Owned) WindowInsetsSides.Vertical else WindowInsetsSides.Top,
            ).padding(horizontal = Theme.spacing.screenSide)
            .padding(vertical = Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        Row(
          Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            icon = Icons.Back,
            contentDescription = stringResource(Res.string.action_back),
            onClick = dispatcher.rememberRelay(SaleAction.Back),
            enabled = offer != Offer.Buying,
            elevation = Theme.elevation.sm,
          )
          headerEnd()
        }
        content()
      }
      // Once the item is owned there is nothing to buy, so there is no counter.
      if (offer != Offer.Owned) {
        CounterFoot {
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
