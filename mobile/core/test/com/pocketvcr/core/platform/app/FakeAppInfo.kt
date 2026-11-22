package com.pocketvcr.core.platform.app

import com.pocketvcr.core.domain.app.AppBuild
import com.pocketvcr.core.domain.app.AppPlatform
import com.pocketvcr.core.domain.app.AppVersion

class FakeAppInfo(
  override val version: AppVersion? = null,
  override val platform: AppPlatform = AppPlatform.Android,
  override val isDebugBuild: Boolean = false,
  override val storeListing: StoreListing? = null,
  override val build: AppBuild? = null,
) : AppInfo
