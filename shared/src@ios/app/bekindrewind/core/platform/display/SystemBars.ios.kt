package app.bekindrewind.core.platform.display

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

@Composable
actual fun HideSystemBarsEffect(hidden: Boolean) {
  DisposableEffect(hidden) {
    IosDisplay.hideSystemBars(hidden)
    onDispose { IosDisplay.hideSystemBars(false) }
  }
}

@Composable
actual fun PaleSystemBarIconsEffect() = Unit
