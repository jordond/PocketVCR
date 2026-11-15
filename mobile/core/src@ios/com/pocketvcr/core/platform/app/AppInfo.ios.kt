package com.pocketvcr.core.platform.app

import platform.Foundation.NSBundle

internal actual fun platformAppInfo(): AppInfo = IosAppInfo

private const val VersionKey = "CFBundleShortVersionString"

internal object IosAppInfo : AppInfo {
  override val platform: AppPlatform = AppPlatform.Ios
  override val isDebugBuild: Boolean get() = debugBuild
  override val version: AppVersion? =
    (NSBundle.mainBundle.objectForInfoDictionaryKey(VersionKey) as? String)?.let(::AppVersion)
}
