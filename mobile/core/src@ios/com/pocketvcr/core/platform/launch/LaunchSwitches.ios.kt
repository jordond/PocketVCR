package com.pocketvcr.core.platform.launch

import platform.Foundation.NSProcessInfo

/**
 * Maestro appends a boolean as the bare key, without the dash that puts it in `NSUserDefaults`.
 */
fun processLaunchSwitches(): LaunchSwitches {
  val arguments =
    NSProcessInfo.processInfo.arguments
      .filterIsInstance<String>()
      .toSet()
  return LaunchSwitches.of { key -> key in arguments }
}
