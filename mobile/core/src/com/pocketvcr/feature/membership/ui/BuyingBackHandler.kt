package com.pocketvcr.feature.membership.ui

import androidx.compose.runtime.Composable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * Nothing goes back while the payment sheet is up.
 */
@Composable
internal fun BuyingBackHandler(offer: ItemOffer) {
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = offer == ItemOffer.Buying,
    onBackCompleted = {},
  )
}
