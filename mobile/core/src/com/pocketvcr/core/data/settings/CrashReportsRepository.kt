package com.pocketvcr.core.data.settings

import com.pocketvcr.core.platform.crash.CrashReports
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.StateFlow

@Inject
internal class CrashReportsRepository(
  private val reports: CrashReports,
) {
  val available: Boolean get() = reports.available

  val on: StateFlow<Boolean> get() = reports.on

  fun setOn(on: Boolean) = reports.setOn(on)

  val inDebugBuilds: StateFlow<Boolean> get() = reports.inDebugBuilds

  fun setInDebugBuilds(on: Boolean) = reports.setInDebugBuilds(on)

  fun sendTestEvent() = reports.sendTestEvent()
}
