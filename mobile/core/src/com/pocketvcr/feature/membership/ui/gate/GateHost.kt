package com.pocketvcr.feature.membership.ui.gate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import com.pocketvcr.core.model.analytics.ScreenKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.feature.membership.ui.components.PurchaseNoticeDialog
import com.pocketvcr.navigation.AppNavigator
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel

/**
 * Holds the members-only sheet above every screen, so no screen owns it. After a purchase the takeover
 * runs over the screen the gate was on, where the locked thing is then open.
 */
@Composable
internal fun GateHost(
  navigator: AppNavigator,
  screen: ScreenKind? = null,
  model: GateModel = metroViewModel(),
  content: @Composable () -> Unit,
) {
  val state by model.collectAsState()
  SideEffect { model.onTop(screen) }

  HandleEvents(model) { event ->
    when (event) {
      GateModel.Event.Joined -> navigator.toJoined(StoreItem.Card)
    }
  }

  content()
  GateSheet(
    gate = state.gate,
    storeOpen = state.storeOpen,
    offer = state.offer,
    onBuy = model::buy,
    onClose = model::close,
    onNotNow = model::notNow,
    aside = state.aside,
    onAside = model::aside,
  )
  PurchaseNoticeDialog(purchase = state.sale.purchase, onClose = model::dismissNotice, onRetry = model::buyAgain)
}
