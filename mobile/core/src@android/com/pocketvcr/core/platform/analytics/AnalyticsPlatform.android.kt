package com.pocketvcr.core.platform.analytics

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.platform.app.AppContext
import io.ktor.client.engine.okhttp.OkHttp
import okio.FileSystem
import okio.Path.Companion.toOkioPath

private const val TabletWidthDp = 600

internal actual fun platformAnalytics(serverAddress: suspend () -> ServerAddress?): AnalyticsPlatform? {
  val context = AppContext.context
  return AnalyticsPlatform(
    files = FileSystem.SYSTEM,
    cacheDirectory = context.cacheDir.toOkioPath(),
    sender = HttpEventSender(serverAddress) { OkHttp.create() },
    facts =
      DeviceFacts(
        os = Build.VERSION.RELEASE.orEmpty(),
        model = Build.MODEL.orEmpty(),
        form = formFactor(context),
      ),
  )
}

// A hinge sensor is a foldable, whichever way it is held.
private fun formFactor(context: Context): FormFactor =
  when {
    context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE) -> FormFactor.Foldable
    context.resources.configuration.smallestScreenWidthDp >= TabletWidthDp -> FormFactor.Tablet
    else -> FormFactor.Phone
  }
