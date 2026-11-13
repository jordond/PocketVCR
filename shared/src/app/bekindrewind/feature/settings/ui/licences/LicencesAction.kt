package app.bekindrewind.feature.settings.ui.licences

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.licences.LicenceId

@Immutable
internal sealed interface LicencesAction {
  data object Back : LicencesAction

  data class Open(
    val id: LicenceId,
  ) : LicencesAction

  data object CloseText : LicencesAction
}
