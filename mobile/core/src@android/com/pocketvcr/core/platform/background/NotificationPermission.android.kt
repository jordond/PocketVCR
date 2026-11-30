package com.pocketvcr.core.platform.background

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.edit

private const val Preferences = "notification_permission"
private const val Asked = "asked"

@Composable
internal actual fun rememberNotificationPermission(onDone: () -> Unit): NotificationPermission {
  val context = LocalContext.current
  val done by rememberUpdatedState(onDone)
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { done() }
  return remember(context, launcher) {
    val preferences = context.getSharedPreferences(Preferences, Context.MODE_PRIVATE)
    val missing = {
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    }
    val markAsked = { preferences.edit { putBoolean(Asked, true) } }
    NotificationPermission(
      shouldExplain = { missing() && !preferences.getBoolean(Asked, false) },
      ask = {
        markAsked()
        if (missing()) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else done()
      },
      skip = {
        markAsked()
        done()
      },
    )
  }
}
