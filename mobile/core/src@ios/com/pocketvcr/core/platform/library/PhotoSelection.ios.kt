package com.pocketvcr.core.platform.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import platform.Photos.PHPhotoLibrary
import platform.PhotosUI.presentLimitedLibraryPickerFromViewController

@Composable
internal actual fun rememberPhotoSelection(onClosed: () -> Unit): (() -> Unit)? {
  val closed by rememberUpdatedState(onClosed)
  val host = LocalUIViewController.current
  return remember(host) {
    {
      val library = PHPhotoLibrary.sharedPhotoLibrary()
      library.presentLimitedLibraryPickerFromViewController(host) { _: List<*>? -> closed() }
    }
  }
}
