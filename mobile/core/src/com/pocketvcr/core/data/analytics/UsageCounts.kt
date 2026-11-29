package com.pocketvcr.core.data.analytics

import com.pocketvcr.core.model.analytics.AnalyticsStatus
import kotlinx.coroutines.flow.StateFlow

internal interface UsageCounts {
  /**
   * Gives false where nothing is ever counted, which is desktop and web. The switch is hidden there.
   */
  val available: Boolean

  val on: StateFlow<Boolean>

  /**
   * Turning it off stops the sender, drops what is queued, asks the server to erase what it holds
   * under this install's analytics ID, and deletes the ID. Turning it on again makes a new one.
   */
  suspend fun setOn(on: Boolean)

  /**
   * Gates a debug build, which counts nothing unless this is on as well.
   */
  val inDebugBuilds: StateFlow<Boolean>

  suspend fun setInDebugBuilds(on: Boolean)

  /**
   * Holds events in memory, and writes and sends nothing, until it is true.
   */
  val noticeShown: StateFlow<Boolean>

  /**
   * Call it once the notice is in front of the user: on the intro's last card, or once on the shelf.
   */
  suspend fun markNoticeShown()

  val status: StateFlow<AnalyticsStatus>

  /**
   * Writes what is waiting and sends everything now, whatever the backoff says.
   */
  fun sendNow()
}
