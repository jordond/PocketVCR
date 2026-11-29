package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.ui.sleeve.SleevePrint

/**
 * Holds the cell's [bounds] in root coordinates, and the [print] of the sleeve as far as the grid can tell.
 */
@Immutable
internal data class CellOrigin(
  val bounds: Rect,
  val print: SleevePrint,
)

@Immutable
internal sealed interface VideoGridAction {
  data object Back : VideoGridAction

  data object Browse : VideoGridAction

  data object ChooseMore : VideoGridAction

  data object OpenSettings : VideoGridAction

  data class Open(
    val id: DeviceVideoId,
    val origin: CellOrigin? = null,
  ) : VideoGridAction

  data object NearEnd : VideoGridAction

  data object Retry : VideoGridAction

  data object Select : VideoGridAction

  data object StopSelecting : VideoGridAction

  data class Pick(
    val id: DeviceVideoId,
  ) : VideoGridAction

  data object Confirm : VideoGridAction

  data object DismissOverLimit : VideoGridAction
}
