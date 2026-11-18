package com.pocketvcr.core.platform.app

import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlin.jvm.JvmInline

@JvmInline
value class AppVersion(
  val value: String,
)

enum class AppPlatform { Android, Ios, Desktop, Web }

interface AppInfo {
  val platform: AppPlatform

  /** Null where the platform cannot say, which is desktop and web. */
  val version: AppVersion?

  /** True in a build made for development, where the switches of the kit gallery work. */
  val isDebugBuild: Boolean

  /** Null where the app does not ship through a store, which is desktop and web. It hides "Rate the app". */
  val storeListing: StoreListing?
}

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
