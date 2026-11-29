package com.pocketvcr.core.platform.app

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.app.AppBuild
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.app.AppVersion
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

internal interface AppInfo {
  val platform: AppPlatform

  /**
   * Null on desktop and web.
   */
  val version: AppVersion?

  /**
   * Android's version code, iOS's bundle version. Null on desktop and web. A condition can name a range of them.
   */
  val build: AppBuild? get() = null

  val isDebugBuild: Boolean

  /**
   * Null on desktop and web, which hides "Rate the app".
   */
  val appListing: AppListing?
}

/**
 * Holds a tape at its start on the rewind logo while the television plays it, as the site's television does.
 */
internal val AppInfo.opensTapeOnLogo: Boolean get() = platform == AppPlatform.Web

internal expect fun platformAppInfo(): AppInfo

@BindingContainer
@ContributesTo(AppScope::class)
internal object AppInfoBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideAppInfo(): AppInfo = platformAppInfo()
}

internal class UnknownAppInfo(
  override val platform: AppPlatform,
) : AppInfo {
  override val version: AppVersion? = null
  override val isDebugBuild: Boolean get() = debugBuild
  override val appListing: AppListing? = null
}
