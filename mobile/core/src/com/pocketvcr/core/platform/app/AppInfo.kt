package com.pocketvcr.core.platform.app

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.app.AppBuild
import com.pocketvcr.core.domain.app.AppPlatform
import com.pocketvcr.core.domain.app.AppVersion
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

interface AppInfo {
  val platform: AppPlatform

  /** Null where the platform cannot say, which is desktop and web. */
  val version: AppVersion?

  /**
   * The build number, as the store counts builds: android's version code, ios's bundle version. Null
   * where the platform cannot say, which is desktop and web. Sent with the config request, where a
   * condition can name a range of builds on one platform.
   */
  val build: AppBuild? get() = null

  /** True in a build made for development, where the switches of the kit gallery work. */
  val isDebugBuild: Boolean

  /** Null where the app does not ship through a store, which is desktop and web. It hides "Rate the app". */
  val storeListing: StoreListing?
}

/**
 * Whether a tape opens on the rewind logo, held at its start while the television plays it, as the
 * site's television does. Only on web.
 */
val AppInfo.opensTapeOnLogo: Boolean get() = platform == AppPlatform.Web

internal expect fun platformAppInfo(): AppInfo

@BindingContainer
@ContributesTo(AppScope::class)
internal object AppInfoModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideAppInfo(): AppInfo = platformAppInfo()
}

internal class UnknownAppInfo(
  override val platform: AppPlatform,
) : AppInfo {
  override val version: AppVersion? = null
  override val isDebugBuild: Boolean get() = debugBuild
  override val storeListing: StoreListing? = null
}
