package com.pocketvcr.core.platform.app

import co.touchlab.kermit.Logger
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.app.AppBuild
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.app.AppVersion

internal actual fun platformAppInfo(): AppInfo = AndroidAppInfo

// The release package, so a debug build with its own application ID still rates the app on Google Play.
private const val PlayPackage = "com.pocketvcr"

private val Log = Logger.withTag("AppInfo")

internal object AndroidAppInfo : AppInfo {
  override val platform: AppPlatform = AppPlatform.Android
  override val isDebugBuild: Boolean get() = debugBuild
  override val appListing: AppListing.Listed =
    AppListing.Listed(
      app = ExternalLink("market://details?id=$PlayPackage"),
      web = ExternalLink("https://play.google.com/store/apps/details?id=$PlayPackage"),
    )

  override val version: AppVersion? by lazy {
    nullOnFailure(Log, "Could not read the version name") {
      val context = AppContext.context
      context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }?.let(::AppVersion)
  }

  override val build: AppBuild? by lazy {
    nullOnFailure(Log, "Could not read the version code") {
      val context = AppContext.context
      context.packageManager.getPackageInfo(context.packageName, 0).buildNumber
    }?.toString().let(AppBuild::parse)
  }
}
