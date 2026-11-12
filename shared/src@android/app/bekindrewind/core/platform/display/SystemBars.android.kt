package app.bekindrewind.core.platform.display

import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.WeakHashMap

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

/**
 * How many screens ask for pale icons in each window. A screen that opens over another one enters
 * the composition before the one under it leaves, so the last to leave must not turn them dark.
 * The count is kept for each window because two activities each have their own.
 */
private val paleIconRequests = WeakHashMap<Window, Int>()

@Composable
actual fun PaleSystemBarIconsEffect() {
  val activity = LocalContext.current.activity ?: return
  DisposableEffect(activity) {
    val window = activity.window
    val controller = WindowCompat.getInsetsController(window, window.decorView)

    fun request(change: Int) {
      val requests = (paleIconRequests[window] ?: 0) + change
      if (requests > 0) paleIconRequests[window] = requests else paleIconRequests.remove(window)
      val dark = requests <= 0
      controller.isAppearanceLightStatusBars = dark
      controller.isAppearanceLightNavigationBars = dark
    }
    request(1)
    onDispose { request(-1) }
  }
}
