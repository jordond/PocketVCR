package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.domain.crash.CrashReports
import kotlinx.coroutines.flow.MutableStateFlow

class FakeCrashReports(
  override val available: Boolean = true,
  on: Boolean = true,
  inDebugBuilds: Boolean = false,
) : CrashReports {
  override val on = MutableStateFlow(on)
  override val inDebugBuilds = MutableStateFlow(inDebugBuilds)
  var testEvents = 0
    private set

  override fun setOn(on: Boolean) {
    this.on.value = on
  }

  override fun setInDebugBuilds(on: Boolean) {
    inDebugBuilds.value = on
  }

  override fun sendTestEvent() {
    testEvents++
  }
}
