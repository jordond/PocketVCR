package com.pocketvcr.feature.membership.ui.category

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.store.Pack

@Immutable
internal sealed interface CategoryAction {
  data object Back : CategoryAction

  data object RetryPrices : CategoryAction

  data class OpenPack(
    val pack: Pack,
  ) : CategoryAction

  data object OpenOwnStore : CategoryAction
}
