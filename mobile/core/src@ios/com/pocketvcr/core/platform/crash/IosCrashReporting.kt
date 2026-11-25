package com.pocketvcr.core.platform.crash

import platform.Foundation.NSBundle
import platform.Foundation.NSUserDefaults

/** Called from the app delegate first thing at launch, before anything else can fail. */
object IosCrashReporting {
  fun start() {
    val info = NSBundle.mainBundle.infoDictionary
    CrashLaunch.start(
      version = info?.get("CFBundleShortVersionString") as? String,
      build = info?.get("CFBundleVersion") as? String,
    )
  }
}

internal actual object CrashSwitchStore {
  private val defaults get() = NSUserDefaults.standardUserDefaults

  actual fun read(
    key: String,
    default: Boolean,
  ): Boolean = if (defaults.objectForKey(key) == null) default else defaults.boolForKey(key)

  actual fun write(
    key: String,
    value: Boolean,
  ) {
    defaults.setBool(value, forKey = key)
  }
}
