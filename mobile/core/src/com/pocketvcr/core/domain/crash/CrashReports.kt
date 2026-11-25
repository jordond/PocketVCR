package com.pocketvcr.core.domain.crash

import kotlinx.coroutines.flow.StateFlow

/**
 * The Crash reports switch in Settings, and the internal settings' tools for it. It is kept apart
 * from the other settings because it is read at launch, before they can be.
 */
interface CrashReports {
  /** False where nothing is ever sent, which is desktop and web. The switch is hidden there. */
  val available: Boolean

  /** The Settings switch. On until it is turned off. */
  val on: StateFlow<Boolean>

  fun setOn(on: Boolean)

  /** A debug build sends nothing unless this is on as well. Off until it is turned on. */
  val inDebugBuilds: StateFlow<Boolean>

  fun setInDebugBuilds(on: Boolean)

  /** Sends a message, for checking that reports arrive. Does nothing while reports are off. */
  fun sendTestEvent()
}

/** Whether reports are sent: the switch is on, and in a debug build the internal switch is on too. */
fun crashReportsWanted(
  on: Boolean,
  debugBuild: Boolean,
  inDebugBuilds: Boolean,
): Boolean = on && (!debugBuild || inDebugBuilds)
