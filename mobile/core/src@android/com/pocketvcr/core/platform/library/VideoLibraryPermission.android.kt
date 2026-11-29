package com.pocketvcr.core.platform.library

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.pocketvcr.core.model.library.LibraryAccess

@Composable
internal actual fun rememberVideoLibraryPermission(onResult: () -> Unit): VideoLibraryPermission {
  val context = LocalContext.current
  val current by rememberUpdatedState(onResult)
  val grants = remember(context) { VideoLibraryGrants(context) }
  val launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
      if (answers.isNotEmpty()) grants.markAsked()
      current()
    }
  return remember(context, grants, launcher) {
    object : VideoLibraryPermission {
      override fun request() {
        if (!grants.declared() || grants.access().lists() || grants.asked()) {
          current()
        } else {
          launch()
        }
      }

      override fun chooseMore() {
        if (grants.access() == LibraryAccess.Limited) launch()
      }

      override fun openSettings() {
        val settings =
          Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(settings)
      }

      private fun launch() {
        launcher.launch(grants.requested.toTypedArray())
      }
    }
  }
}
