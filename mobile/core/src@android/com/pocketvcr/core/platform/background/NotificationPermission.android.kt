package com.pocketvcr.core.platform.background

import android.Manifest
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

@Composable
internal actual fun rememberNotificationPermission(onDone: () -> Unit): () -> Unit {
  val context = LocalContext.current
  val done by rememberUpdatedState(onDone)
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { done() }
  return remember(context, launcher) {
    {
      val needed =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
      if (needed) {
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
      } else {
        done()
      }
    }
  }
}
