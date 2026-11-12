package app.bekindrewind.core.platform.display

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

@Composable
actual fun HideSystemBarsEffect(hidden: Boolean) {
  val activity = LocalContext.current.activity ?: return
  DisposableEffect(activity, hidden) {
    val bars = WindowInsetsCompat.Type.systemBars()
    val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
    if (hidden) {
      controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller.hide(bars)
    } else {
      controller.show(bars)
    }
    onDispose {
      // Turning the display recreates the activity, and that must not bring the bars back.
      if (!activity.isChangingConfigurations) controller.show(bars)
    }
  }
}
