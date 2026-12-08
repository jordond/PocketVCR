package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.export.ClockField
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.platform.export.SaveDestination

@Immutable
internal sealed interface ExportAction {
  data object Back : ExportAction

  data object Rename : ExportAction

  data object TogglePreview : ExportAction

  data class SetQuality(
    val quality: ExportQuality,
  ) : ExportAction

  data class SetShape(
    val shape: PictureShape,
  ) : ExportAction

  data class SetOnScreenText(
    val text: TextChoice,
  ) : ExportAction

  data class SetOwnTitle(
    val title: String,
  ) : ExportAction

  data class StepOwnClock(
    val field: ClockField,
    val by: Int,
  ) : ExportAction

  data class SetOwnShowsDate(
    val on: Boolean,
  ) : ExportAction

  data class SetLeader(
    val on: Boolean,
  ) : ExportAction

  data class SetHiss(
    val on: Boolean,
  ) : ExportAction

  /**
   * A guest tapped the row that says their copy has the watermark.
   */
  data object AskAboutWatermark : ExportAction

  data object Start : ExportAction

  data object AskCancel : ExportAction

  data object ConfirmCancel : ExportAction

  data object DismissCancel : ExportAction

  data class Save(
    val destination: SaveDestination,
  ) : ExportAction

  data object Retry : ExportAction

  data object OpenOffer : ExportAction
}
