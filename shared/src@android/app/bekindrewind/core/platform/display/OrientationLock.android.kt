package app.bekindrewind.core.platform.display

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun LockOrientationEffect(orientation: ScreenOrientation?) {
  val activity = LocalContext.current.activity ?: return
  DisposableEffect(activity, orientation) {
    activity.requestedOrientation =
      when (orientation) {
        ScreenOrientation.Portrait -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        ScreenOrientation.Landscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        null -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      }
    onDispose {
      // Turning the display recreates the activity, and that must not give the lock up.
      if (!activity.isChangingConfigurations) {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      }
    }
  }
}

internal val Context.activity: Activity?
  get() =
    when (this) {
      is Activity -> this
      is ContextWrapper -> baseContext.activity
      else -> null
    }
