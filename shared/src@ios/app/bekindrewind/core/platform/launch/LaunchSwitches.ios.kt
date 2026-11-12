package app.bekindrewind.core.platform.launch

import platform.Foundation.NSProcessInfo

/**
 * Maestro appends a boolean argument as the bare key, without the dash that would put it in
 * `NSUserDefaults`, so a switch is on when its key is among the process arguments at all.
 */
fun processLaunchSwitches(): LaunchSwitches {
  val arguments =
    NSProcessInfo.processInfo.arguments
      .filterIsInstance<String>()
      .toSet()
  return LaunchSwitches.of { key -> key in arguments }
}
