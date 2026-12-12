package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.MediaFailure
import kotlinx.coroutines.flow.StateFlow

/**
 * Kept apart from the other settings because it is read at launch, before they can be.
 */
internal interface CrashReports {
  /**
   * False on desktop and web, where the switch is hidden.
   */
  val available: Boolean

  /**
   * On until it is turned off.
   */
  val on: StateFlow<Boolean>

  fun setOn(on: Boolean)

  /**
   * A debug build sends nothing unless this is on as well. Off until it is turned on.
   */
  val inDebugBuilds: StateFlow<Boolean>

  fun setInDebugBuilds(on: Boolean)

  /**
   * Does nothing while reports are off.
   */
  fun sendTestEvent()

  /**
   * Sends [failure] because the user asked to, so also while reports are off: then Sentry starts for this one report
   * only, with no crash tracking, breadcrumbs or Support ID, and stops again. Blocks while the report is sent, so it is
   * called off the main thread.
   */
  suspend fun sendReport(failure: MediaFailure)
}
