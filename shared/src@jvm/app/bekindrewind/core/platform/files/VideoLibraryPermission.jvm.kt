package app.bekindrewind.core.platform.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

@Composable
actual fun rememberVideoLibraryPermission(onResult: () -> Unit): VideoLibraryPermission {
  val current by rememberUpdatedState(onResult)
  return object : VideoLibraryPermission {
    override fun request() = current()

    override fun chooseMore() = Unit

    override fun openSettings() = Unit
  }
}
