package com.pocketvcr.core.platform.app

import com.pocketvcr.core.domain.app.AppPlatform

internal actual fun platformAppInfo(): AppInfo = UnknownAppInfo(AppPlatform.Desktop)
