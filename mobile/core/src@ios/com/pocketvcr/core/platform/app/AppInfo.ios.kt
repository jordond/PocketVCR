package com.pocketvcr.core.platform.app

import com.pocketvcr.core.model.app.AppBuild
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.app.AppVersion
import platform.Foundation.NSBundle

internal actual fun platformAppInfo(): AppInfo = IosAppInfo

// The app's Apple ID in App Store Connect.
private const val AppStoreId = "6838862859"

internal object IosAppInfo : AppInfo {
  override val platform: AppPlatform = AppPlatform.Ios
  override val isDebugBuild: Boolean get() = debugBuild
  override val appListing: AppListing =
    AppListing.Listed(
      app = ExternalLink("itms-apps://apps.apple.com/app/id$AppStoreId?action=write-review"),
      web = ExternalLink("https://apps.apple.com/app/id$AppStoreId?action=write-review"),
    )
  override val version: AppVersion? =
    (NSBundle.mainBundle.objectForInfoDictionaryKey(BundleKeys.Version) as? String)?.let(::AppVersion)
  override val build: AppBuild? =
    AppBuild.parse(NSBundle.mainBundle.objectForInfoDictionaryKey(BundleKeys.Build) as? String)
}
