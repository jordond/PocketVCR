package com.pocketvcr.core.platform.app

import android.content.pm.ApplicationInfo
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context

internal actual val debugBuild: Boolean
  get() = FileKit.context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
