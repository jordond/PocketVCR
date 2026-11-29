package com.pocketvcr.core.platform.display

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

@Composable
internal actual fun HideSystemBarsEffect(hidden: Boolean) {
  DisposableEffect(hidden) {
    IosDisplay.hideSystemBars(hidden)
    onDispose { IosDisplay.hideSystemBars(false) }
  }
}

@Composable
internal actual fun PaleSystemBarIconsEffect() = Unit
