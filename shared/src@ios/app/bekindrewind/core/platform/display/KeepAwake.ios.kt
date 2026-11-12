package app.bekindrewind.core.platform.display

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication

@Composable
actual fun KeepAwakeEffect() {
  DisposableEffect(Unit) {
    UIApplication.sharedApplication.idleTimerDisabled = true
    onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
  }
}
