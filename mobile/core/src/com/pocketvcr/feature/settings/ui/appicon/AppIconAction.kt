package com.pocketvcr.feature.settings.ui.appicon

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.appicon.AppIcon

@Immutable
internal sealed interface AppIconAction {
  data object Back : AppIconAction

  data class Select(
    val icon: AppIcon,
  ) : AppIconAction

  data object Apply : AppIconAction

  data object ConfirmApply : AppIconAction

  data object DismissWarning : AppIconAction
}
