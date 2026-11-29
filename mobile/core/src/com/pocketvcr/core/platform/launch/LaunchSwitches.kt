package com.pocketvcr.core.platform.launch

/**
 * Maestro sends each as a `launchApp` argument: an intent extra on Android, a process argument on iOS.
 */
data class LaunchSwitches(
  /**
   * Endless animations hold still so a flow can wait for the screen, and a `Sticker`'s arrival and the warm-up skip.
   */
  val automation: Boolean = false,
  /**
   * Owns everything through the development override, so store screenshots show no price, lock or
   * watermark. The override is kept, so it outlasts this launch. Does nothing in a release build.
   */
  val ownsEverything: Boolean = false,
) {
  companion object {
    const val AutomationKey = "com.pocketvcr.automation.IS_AUTOMATION"
    const val OwnsEverythingKey = "com.pocketvcr.automation.OWNS_EVERYTHING"

    fun of(isSet: (key: String) -> Boolean): LaunchSwitches =
      LaunchSwitches(automation = isSet(AutomationKey), ownsEverything = isSet(OwnsEverythingKey))
  }
}
