package app.bekindrewind.feature.export.ui

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.platform.files.Destination
import app.bekindrewind.core.platform.files.SaveResult
import app.bekindrewind.core.platform.media.ExportQuality

@Immutable
internal sealed interface ExportAction {
  data object Back : ExportAction

  data class SetQuality(
    val quality: ExportQuality,
  ) : ExportAction

  data class SetOnScreenText(
    val text: TextChoice,
  ) : ExportAction

  data object Start : ExportAction

  data object AskCancel : ExportAction

  data object ConfirmCancel : ExportAction

  data object DismissCancel : ExportAction

  data class Save(
    val destination: Destination,
  ) : ExportAction

  data object Retry : ExportAction
}
