package com.pocketvcr.core.platform.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

@Composable
internal actual fun rememberVideoLibraryPermission(onResult: () -> Unit): VideoLibraryPermission {
  val current by rememberUpdatedState(onResult)
  return object : VideoLibraryPermission {
    override fun request() = current()

    override fun chooseMore() = Unit

    override fun openSettings() = Unit
  }
}
