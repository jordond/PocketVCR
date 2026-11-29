package com.pocketvcr.core.model.crash

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrashReportsWantedTest {
  @Test
  fun crashReportsWanted_releaseBuild_followsTheSwitch() {
    assertTrue(crashReportsWanted(on = true, debugBuild = false, inDebugBuilds = false))
    assertFalse(crashReportsWanted(on = false, debugBuild = false, inDebugBuilds = true))
  }

  @Test
  fun crashReportsWanted_debugBuild_needsBothSwitches() {
    assertFalse(crashReportsWanted(on = true, debugBuild = true, inDebugBuilds = false))
    assertFalse(crashReportsWanted(on = false, debugBuild = true, inDebugBuilds = true))
    assertTrue(crashReportsWanted(on = true, debugBuild = true, inDebugBuilds = true))
  }
}
