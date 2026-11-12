package app.bekindrewind.core.platform.media

import androidx.compose.runtime.Immutable

/** Why a video could not be read, played or exported. */
@Immutable
sealed interface MediaError {
  data object Unreadable : MediaError

  data object Unsupported : MediaError

  data object NoSpace : MediaError

  /** The app went to the background while it worked. */
  data object Interrupted : MediaError

  /** Another export is running. Only one runs at a time. */
  data object Busy : MediaError

  data class Unknown(
    val detail: String,
  ) : MediaError
}
