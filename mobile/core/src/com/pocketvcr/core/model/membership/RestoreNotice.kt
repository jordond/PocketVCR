package com.pocketvcr.core.model.membership

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.store.BillingFailure

@Immutable
internal sealed interface RestoreNotice {
  data object NothingToRestore : RestoreNotice

  data class Failed(
    val failure: BillingFailure,
  ) : RestoreNotice
}
