package app.bekindrewind.core.platform.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberPhotoSelection(onClosed: () -> Unit): (() -> Unit)? {
  val permission = rememberVideoLibraryPermission(onClosed)
  return remember(permission) { permission::chooseMore }
}
