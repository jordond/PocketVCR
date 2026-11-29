package com.pocketvcr.feature.membership.ui.category

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.store.Pack

@Immutable
internal sealed interface CategoryAction {
  data object Back : CategoryAction

  data object RetryPrices : CategoryAction

  data class OpenPack(
    val pack: Pack,
  ) : CategoryAction

  data object OpenOwnStore : CategoryAction

  data object BuyBundle : CategoryAction

  data object CheckBundleHold : CategoryAction

  data object RetryBundlePrice : CategoryAction

  data object DismissNotice : CategoryAction

  data object BuyAgain : CategoryAction
}
