package app.bekindrewind.core.platform.app

class FakeAppInfo(
  override val version: AppVersion? = null,
  override val platform: AppPlatform = AppPlatform.Android,
) : AppInfo
