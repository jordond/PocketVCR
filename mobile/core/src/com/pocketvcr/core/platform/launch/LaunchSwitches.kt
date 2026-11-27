package com.pocketvcr.core.platform.launch

/**
 * What a UI automation run turns on when it launches the app. Maestro sends a switch as a
 * `launchApp` argument, which reaches Android as an intent extra and iOS as a process argument.
 */
data class LaunchSwitches(
  /**
   * Endless animations hold still, so a flow can wait for the screen to settle. Two that do end
   * are skipped as well: the arrival of a `Sticker` and the television's warm-up.
   */
  val automation: Boolean = false,
  /**
   * Everything in the store is owned, through the development override, so the store screenshots
   * show no price, lock or watermark. The override is kept, so it outlasts the launch that set it.
   * It does nothing in a release build.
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
