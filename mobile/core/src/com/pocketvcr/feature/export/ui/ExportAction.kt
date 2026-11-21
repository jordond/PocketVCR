package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.export.ExportQuality
import com.pocketvcr.core.platform.files.Destination
import com.pocketvcr.core.platform.files.SaveResult

@Immutable
internal sealed interface ExportAction {
  data object Back : ExportAction

  data object Rename : ExportAction

  data class SetQuality(
    val quality: ExportQuality,
  ) : ExportAction

  data class SetOnScreenText(
    val text: TextChoice,
  ) : ExportAction

  /** A guest tapped the row that says their copy has the watermark. */
  data object AskAboutWatermark : ExportAction

  data object Start : ExportAction

  data object AskCancel : ExportAction

  data object ConfirmCancel : ExportAction

  data object DismissCancel : ExportAction

  data class Save(
    val destination: Destination,
  ) : ExportAction

  data object Retry : ExportAction

  /** The offer under the save buttons was tapped. */
  data object OpenOffer : ExportAction
}
