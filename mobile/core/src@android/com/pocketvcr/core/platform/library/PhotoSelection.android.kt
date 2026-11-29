package com.pocketvcr.core.platform.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
internal actual fun rememberPhotoSelection(onClosed: () -> Unit): (() -> Unit)? {
  val permission = rememberVideoLibraryPermission(onClosed)
  return remember(permission) { permission::chooseMore }
}
