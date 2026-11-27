package com.pocketvcr.core.platform.analytics

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.pocketvcr.core.domain.config.ConfigServer
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context
import io.ktor.client.engine.okhttp.OkHttp
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File

/** The smallest width, in dp, of a screen that is a tablet's. */
private const val TabletWidthDp = 600

internal actual fun platformAnalyticsParts(server: ConfigServer): AnalyticsParts? {
  val context = FileKit.context
  return AnalyticsParts(
    // In the cache: not backed up, and the system may empty it, which only loses counts.
    segments = FileSegments(FileSystem.SYSTEM, File(context.cacheDir, UsageQueueDirectory).toOkioPath()),
    sender = HttpEventSender(server) { OkHttp.create() },
    facts =
      DeviceFacts(
        os = Build.VERSION.RELEASE.orEmpty(),
        model = Build.MODEL.orEmpty(),
        form = formFactor(context),
      ),
  )
}

/** A hinge sensor is a foldable, whichever way it is held; otherwise the screen's smallest width says. */
private fun formFactor(context: Context): FormFactor =
  when {
    context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE) -> FormFactor.Foldable
    context.resources.configuration.smallestScreenWidthDp >= TabletWidthDp -> FormFactor.Tablet
    else -> FormFactor.Phone
  }
