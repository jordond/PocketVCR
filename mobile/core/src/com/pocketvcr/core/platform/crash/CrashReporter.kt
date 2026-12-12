package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.CrashConfig
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.store.AppUserId

/**
 * Every call before [start], after [stop], or on desktop and web does nothing.
 */
internal interface CrashReporter {
  /**
   * Called once at launch when the switch is on, and again when it is turned back on.
   */
  fun start(config: CrashConfig)

  fun stop()

  /**
   * Null while there is no Support ID yet.
   */
  fun setUser(id: AppUserId?)

  fun captureFailure(failure: MediaFailure)

  /**
   * Sends [failure] as one the user chose to report, with a note that says so.
   */
  fun captureReport(failure: MediaFailure)

  /**
   * For checking from the internal settings that reports arrive.
   */
  fun sendTest()
}
