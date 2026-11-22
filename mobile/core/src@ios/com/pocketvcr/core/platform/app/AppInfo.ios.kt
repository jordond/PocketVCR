package com.pocketvcr.core.platform.app

import com.pocketvcr.core.domain.app.AppBuild
import com.pocketvcr.core.domain.app.AppPlatform
import com.pocketvcr.core.domain.app.AppVersion
import platform.Foundation.NSBundle

internal actual fun platformAppInfo(): AppInfo = IosAppInfo

private const val VersionKey = "CFBundleShortVersionString"

private const val BuildKey = "CFBundleVersion"

/** The app's Apple ID in App Store Connect. Null until the app has a listing, and "Rate the app" does nothing until then. */
private val AppStoreId: String? = null

internal object IosAppInfo : AppInfo {
  override val platform: AppPlatform = AppPlatform.Ios
  override val isDebugBuild: Boolean get() = debugBuild
  override val storeListing: StoreListing =
    AppStoreId?.let { id ->
      StoreListing.Listed(
        app = Link("itms-apps://apps.apple.com/app/id$id?action=write-review"),
        web = Link("https://apps.apple.com/app/id$id?action=write-review"),
      )
    } ?: StoreListing.Pending
  override val version: AppVersion? =
    (NSBundle.mainBundle.objectForInfoDictionaryKey(VersionKey) as? String)?.let(::AppVersion)
  override val build: AppBuild? =
    AppBuild.parse(NSBundle.mainBundle.objectForInfoDictionaryKey(BuildKey) as? String)
}
