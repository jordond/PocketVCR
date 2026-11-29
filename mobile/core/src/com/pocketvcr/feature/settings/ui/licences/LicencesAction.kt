package com.pocketvcr.feature.settings.ui.licences

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.licences.LicenceId

@Immutable
internal sealed interface LicencesAction {
  data object Back : LicencesAction

  data class Open(
    val id: LicenceId,
  ) : LicencesAction

  data object CloseText : LicencesAction
}
