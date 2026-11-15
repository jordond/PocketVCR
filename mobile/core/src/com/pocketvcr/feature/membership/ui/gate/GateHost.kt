package com.pocketvcr.feature.membership.ui.gate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.ui.components.PurchaseNoticeDialog
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalGate
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel

/**
 * Holds the members-only sheet above every screen and gives [content] the way to open it, so a
 * gate is one call and no screen owns the sheet. After a purchase the takeover runs over
 * the screen the gate was on, where the locked thing is then open.
 */
@Composable
internal fun GateHost(
  model: GateModel = metroViewModel(),
  content: @Composable () -> Unit,
) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val open = remember<(Gate) -> Unit>(model) { model::open }

  HandleEvents(model) { event ->
    when (event) {
      GateModel.Event.Joined -> navigator.toJoined(StoreItem.Card)
    }
  }

  CompositionLocalProvider(LocalGate provides open, content = content)
  GateSheet(
    gate = state.gate,
    storeOpen = state.storeOpen,
    offer = state.offer,
    onBuy = model::buy,
    onClose = model::close,
  )
  PurchaseNoticeDialog(purchase = state.purchase, onClose = model::dismissNotice, onRetry = model::buyAgain)
}
