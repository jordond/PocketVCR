package com.pocketvcr.feature.membership.ui.joined

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface JoinedAction {
  data object CarryOn : JoinedAction
}
