package app.bekindrewind.core.platform.files

import androidx.compose.runtime.Composable

interface VideoLibraryPermission {
  /** Asks for access where the platform asks on first add, otherwise calls back at once. */
  fun request()

  /** Lets the user change which videos are shared. */
  fun chooseMore()

  /** Opens the system's settings for this app. */
  fun openSettings()
}

/**
 * [onResult] is called when a request has been answered, or at once where there is nothing to ask,
 * and again when the picker for more shared videos closes.
 */
@Composable
expect fun rememberVideoLibraryPermission(onResult: () -> Unit): VideoLibraryPermission
