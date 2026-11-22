package com.pocketvcr.core.platform.app

import android.os.Build
import com.pocketvcr.core.domain.app.AppBuild
import com.pocketvcr.core.domain.app.AppPlatform
import com.pocketvcr.core.domain.app.AppVersion
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context

internal actual fun platformAppInfo(): AppInfo = AndroidAppInfo

/** The release package, so a debug build with its own application ID still rates the app on Google Play. */
private const val PlayPackage = "com.pocketvcr"

internal object AndroidAppInfo : AppInfo {
  override val platform: AppPlatform = AppPlatform.Android
  override val isDebugBuild: Boolean get() = debugBuild
  override val storeListing: StoreListing.Listed =
    StoreListing.Listed(
      app = Link("market://details?id=$PlayPackage"),
      web = Link("https://play.google.com/store/apps/details?id=$PlayPackage"),
    )

  override val version: AppVersion? by lazy {
    runCatching {
      val context = FileKit.context
      context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()?.let(::AppVersion)
  }

  override val build: AppBuild? by lazy {
    runCatching {
      val context = FileKit.context
      val info = context.packageManager.getPackageInfo(context.packageName, 0)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        info.longVersionCode
      } else {
        @Suppress("DEPRECATION")
        info.versionCode.toLong()
      }
    }.getOrNull()?.toString().let(AppBuild::parse)
  }
}
