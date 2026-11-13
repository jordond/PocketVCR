package app.bekindrewind.core.platform.app

import app.bekindrewind.core.di.AppScope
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
}
