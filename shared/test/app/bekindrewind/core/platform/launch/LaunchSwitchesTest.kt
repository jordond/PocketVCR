package app.bekindrewind.core.platform.launch

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LaunchSwitchesTest {
  @Test
  fun automationKeySet_freezesMotion() {
    val switches = LaunchSwitches.of { key -> key == "app.bekindrewind.automation.IS_AUTOMATION" }

    assertTrue(switches.automation)
  }

  @Test
  fun noKey_leavesMotionRunning() {
    val switches = LaunchSwitches.of { false }

    assertFalse(switches.automation)
  }
}
