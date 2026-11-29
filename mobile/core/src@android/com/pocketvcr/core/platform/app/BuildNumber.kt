package com.pocketvcr.core.platform.app

import android.content.pm.PackageInfo
import android.os.Build

internal val PackageInfo.buildNumber: Long
  get() =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      longVersionCode
    } else {
      @Suppress("DEPRECATION")
      versionCode.toLong()
    }
