package com.pocketvcr.core.model.media

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface MediaError {
  data object Unreadable : MediaError

  data object Unsupported : MediaError

  data object NoSpace : MediaError

  /**
   * The app went to the background while it worked, or the system took its codec back.
   */
  data object Interrupted : MediaError

  /**
   * Another export is running. Only one runs at a time.
   */
  data object Busy : MediaError

  data class Unknown(
    val detail: String,
  ) : MediaError
}
