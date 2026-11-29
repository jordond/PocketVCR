package com.pocketvcr.core.platform.app

import com.pocketvcr.core.model.app.AppBuild
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.app.AppVersion

internal class FakeAppInfo(
  override val version: AppVersion? = null,
  override val platform: AppPlatform = AppPlatform.Android,
  override val isDebugBuild: Boolean = false,
  override val appListing: AppListing? = null,
  override val build: AppBuild? = null,
) : AppInfo
