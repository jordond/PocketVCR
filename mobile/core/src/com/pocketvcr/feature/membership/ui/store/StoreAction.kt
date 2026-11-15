package com.pocketvcr.feature.membership.ui.store

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.store.PackKind

@Immutable
internal sealed interface StoreAction {
  data object Back : StoreAction

  data object RetryPrices : StoreAction

  data object OpenCard : StoreAction

  data object OpenOwnStore : StoreAction

  data class OpenCategory(
    val kind: PackKind,
  ) : StoreAction

  data object Restore : StoreAction

  data object DismissRestoreNotice : StoreAction
}
