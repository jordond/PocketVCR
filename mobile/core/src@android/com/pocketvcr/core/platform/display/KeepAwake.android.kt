package com.pocketvcr.core.platform.display

import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.pocketvcr.core.platform.app.activity

@Composable
internal actual fun KeepAwakeEffect() {
  val activity = LocalContext.current.activity ?: return
  DisposableEffect(activity) {
    activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
  }
}
