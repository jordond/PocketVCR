package app.bekindrewind.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.library.DeviceVideoId

@Immutable
internal sealed interface VideoGridAction {
  data object Back : VideoGridAction

  /** Opens the system picker, for videos the grid does not show. */
  data object Browse : VideoGridAction

  /** Lets the user share more videos with the app. */
  data object ChooseMore : VideoGridAction

  data object OpenSettings : VideoGridAction

  data class Open(
    val id: DeviceVideoId,
  ) : VideoGridAction

  /** The last rows are close to being scrolled into view. */
  data object NearEnd : VideoGridAction

  data object Retry : VideoGridAction
}
