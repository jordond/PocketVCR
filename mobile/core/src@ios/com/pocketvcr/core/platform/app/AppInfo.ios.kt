package com.pocketvcr.core.platform.app

import com.pocketvcr.core.model.app.AppBuild
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.app.AppVersion
import platform.Foundation.NSBundle

internal actual fun platformAppInfo(): AppInfo = IosAppInfo

// The app's Apple ID in App Store Connect. "Rate the app" does nothing while it is null.
private val AppStoreId: String? = null

internal object IosAppInfo : AppInfo {
  override val platform: AppPlatform = AppPlatform.Ios
  override val isDebugBuild: Boolean get() = debugBuild
  override val appListing: AppListing =
    AppStoreId?.let { id ->
      AppListing.Listed(
        app = ExternalLink("itms-apps://apps.apple.com/app/id$id?action=write-review"),
        web = ExternalLink("https://apps.apple.com/app/id$id?action=write-review"),
      )
    } ?: AppListing.Pending
  override val version: AppVersion? =
    (NSBundle.mainBundle.objectForInfoDictionaryKey(BundleKeys.Version) as? String)?.let(::AppVersion)
  override val build: AppBuild? =
    AppBuild.parse(NSBundle.mainBundle.objectForInfoDictionaryKey(BundleKeys.Build) as? String)
}
