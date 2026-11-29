package com.pocketvcr.core.platform.app

import android.content.pm.ApplicationInfo

internal actual val debugBuild: Boolean
  get() = AppContext.context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
