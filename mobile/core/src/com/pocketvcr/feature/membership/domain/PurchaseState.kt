package com.pocketvcr.feature.membership.domain

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface PurchaseState {
  data object Idle : PurchaseState

  /**
   * The system's payment sheet is up.
   */
  data object InProgress : PurchaseState

  data class Notice(
    val notice: PurchaseNotice,
  ) : PurchaseState
}
