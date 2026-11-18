package com.pocketvcr.core.platform.app

class FakeAppInfo(
  override val version: AppVersion? = null,
  override val platform: AppPlatform = AppPlatform.Android,
  override val isDebugBuild: Boolean = false,
  override val storeListing: StoreListing? = null,
) : AppInfo
