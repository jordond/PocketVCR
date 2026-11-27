package com.pocketvcr.core.domain.analytics

import kotlinx.coroutines.flow.StateFlow

/**
 * Counts what is used (docs/decisions.md, D289): a closed list of events, each an enum, a flag or a
 * bucket. Never a tape's name, a label's text, a file's name or path, or an exact duration.
 *
 * It is lossy on purpose. [track] costs the caller one small object and nothing else: it never
 * suspends, blocks or throws, and an event is dropped before it costs a frame, a launch or a copy.
 */
interface Analytics {
  fun track(event: AnalyticsEvent)
}

/** Where nothing is counted: desktop and web. */
object NoAnalytics : Analytics {
  override fun track(event: AnalyticsEvent) = Unit
}

/**
 * The Usage counts switch in Settings, the notice that comes before anything is sent, and the
 * internal settings' tools for both.
 */
interface UsageCounts {
  /** False where nothing is ever counted, which is desktop and web. The switch is hidden there. */
  val available: Boolean

  /** The Settings switch. On until it is turned off. */
  val on: StateFlow<Boolean>

  /**
   * Turning it off stops the sender, drops what is queued, asks the server to erase what it holds
   * under this install's analytics ID, and deletes the ID. Turning it on again makes a new one.
   */
  suspend fun setOn(on: Boolean)

  /** A debug build counts nothing unless this is on as well. Off until it is turned on. */
  val inDebugBuilds: StateFlow<Boolean>

  suspend fun setInDebugBuilds(on: Boolean)

  /** Whether the notice has been shown. Until it has, events wait in memory and nothing is written or sent. */
  val noticeShown: StateFlow<Boolean>

  /** The notice has been put in front of the user: on the intro's last card, or once on the shelf. */
  suspend fun markNoticeShown()

  /** What the pipeline has done since launch, for the internal settings. */
  val status: StateFlow<AnalyticsStatus>

  /** Writes what is waiting and sends everything now, whatever the backoff says. */
  fun sendNow()
}

/** The pipeline's counters since launch, and its analytics ID, for the internal settings. */
data class AnalyticsStatus(
  /** The analytics ID, or null while none has been made or the switch is off. */
  val id: String? = null,
  /** Events waiting in memory and on disk. */
  val queued: Int = 0,
  val sent: Int = 0,
  val dropped: Int = 0,
  val lastError: String? = null,
)

/** Whether events are counted: the switch is on, in a debug build the internal switch is on too, and no UI automation runs. */
fun usageCountsWanted(
  on: Boolean,
  debugBuild: Boolean,
  inDebugBuilds: Boolean,
  automation: Boolean,
): Boolean = on && !automation && (!debugBuild || inDebugBuilds)
