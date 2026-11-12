package app.bekindrewind.core.platform.launch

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
) {
  companion object {
    const val AutomationKey = "app.bekindrewind.automation.IS_AUTOMATION"

    fun of(isSet: (key: String) -> Boolean): LaunchSwitches = LaunchSwitches(automation = isSet(AutomationKey))
  }
}
