package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.ui.components.SleevePrint

/**
 * The cell a video was picked from: its [bounds] in root coordinates, which its picture leaves, and
 * the [print] of the sleeve the video gets as far as the grid can tell.
 */
@Immutable
internal data class CellOrigin(
  val bounds: Rect,
  val print: SleevePrint,
)

@Immutable
internal sealed interface VideoGridAction {
  data object Back : VideoGridAction

  /** Opens the system picker, for videos the grid does not show. */
  data object Browse : VideoGridAction

  /** Lets the user share more videos with the app. */
  data object ChooseMore : VideoGridAction

  data object OpenSettings : VideoGridAction

  /** [origin] is the cell as it was on the screen when it was tapped. */
  data class Open(
    val id: DeviceVideoId,
    val origin: CellOrigin? = null,
  ) : VideoGridAction

  /** The last rows are close to being scrolled into view. */
  data object NearEnd : VideoGridAction

  data object Retry : VideoGridAction
}
