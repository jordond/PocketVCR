package com.pocketvcr.feature.membership.ui

import androidx.compose.runtime.Composable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.ui.locals.LocalAppNavigator
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.extensions.HandleEvents

/**
 * Binds a page that sells one item to its model: a purchase is celebrated with the takeover
 *, and nothing goes back while the system's payment sheet is up.
 */
@Composable
internal fun rememberSaleDispatcher(
  model: SaleModel,
  offer: Offer,
): Dispatcher<SaleAction> {
  val navigator = LocalAppNavigator.current
  val buying = offer == Offer.Buying

  HandleEvents(model) { event ->
    when (event) {
      is SaleModel.Event.Bought -> navigator.toJoined(event.item)
    }
  }

  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = buying,
    onBackCompleted = {},
  )

  return rememberDispatcher { action ->
    when (action) {
      SaleAction.Back -> if (!buying) navigator.back()
      SaleAction.RetryPrice -> model.loadPrices()
      SaleAction.Buy -> model.buy()
      SaleAction.CheckHold -> model.checkHold()
      SaleAction.DismissNotice -> model.dismissNotice()
      SaleAction.BuyAgain -> model.buyAgain()
    }
  }
}
