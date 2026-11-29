package com.pocketvcr.feature.membership.ui

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface SaleAction {
  data object Back : SaleAction

  data object RetryPrice : SaleAction

  data object Buy : SaleAction

  data object CheckHold : SaleAction

  data object DismissNotice : SaleAction

  data object BuyAgain : SaleAction
}
