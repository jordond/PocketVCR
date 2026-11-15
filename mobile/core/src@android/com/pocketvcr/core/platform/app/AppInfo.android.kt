package com.pocketvcr.core.platform.app

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context

internal actual fun platformAppInfo(): AppInfo = AndroidAppInfo

internal object AndroidAppInfo : AppInfo {
  override val platform: AppPlatform = AppPlatform.Android
  override val isDebugBuild: Boolean get() = debugBuild

  override val version: AppVersion? by lazy {
    runCatching {
      val context = FileKit.context
      context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()?.let(::AppVersion)
  }
}
