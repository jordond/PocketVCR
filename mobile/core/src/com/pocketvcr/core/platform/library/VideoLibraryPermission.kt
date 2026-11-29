package com.pocketvcr.core.platform.library

import androidx.compose.runtime.Composable

internal interface VideoLibraryPermission {
  /**
   * Calls back at once where the platform does not ask on first add.
   */
  fun request()

  fun chooseMore()

  fun openSettings()
}

/**
 * [onResult] is called once a request is answered, at once where there is nothing to ask, and when the picker closes.
 */
@Composable
internal expect fun rememberVideoLibraryPermission(onResult: () -> Unit): VideoLibraryPermission
