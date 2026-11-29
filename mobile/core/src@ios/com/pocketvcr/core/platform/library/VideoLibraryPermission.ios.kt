package com.pocketvcr.core.platform.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString

@Composable
internal actual fun rememberVideoLibraryPermission(onResult: () -> Unit): VideoLibraryPermission {
  val current by rememberUpdatedState(onResult)
  val choosePhotos = rememberPhotoSelection { current() }
  return remember(choosePhotos) {
    object : VideoLibraryPermission {
      override fun request() = askPhotoLibraryAccess { current() }

      override fun chooseMore() {
        choosePhotos?.invoke()
      }

      override fun openSettings() {
        val settings = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(settings, options = emptyMap<Any?, Any>(), completionHandler = null)
      }
    }
  }
}
