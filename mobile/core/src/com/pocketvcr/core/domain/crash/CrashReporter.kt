package com.pocketvcr.core.domain.crash

import com.pocketvcr.core.domain.store.AppUserId

/**
 * Sends crash and failure reports while the Crash reports switch is on. Every call before
 * [start] or after [stop] does nothing, and so does every call on desktop and web.
 */
interface CrashReporter {
  /** Starts reporting. Called once at launch when the switch is on, and again when it is turned back on. */
  fun start(config: CrashConfig)

  /** Stops reporting until [start] is called again. */
  fun stop()

  /** Names the reports with the Support ID, or with nothing when there is none yet. */
  fun setUser(id: AppUserId?)

  /** Reports a playback or export failure the app handled, so failures are counted across devices. */
  fun captureFailure(failure: MediaFailure)

  /** Sends a message, for checking from the internal settings that reports arrive. */
  fun sendTest()
}

/** Where reports go and how they are labelled. */
data class CrashConfig(
  val dsn: String,
  /** `com.pocketvcr@<version>+<build>`, see [releaseName]. */
  val release: String,
  val environment: CrashEnvironment,
)

enum class CrashEnvironment(
  val wireName: String,
) {
  Production("production"),
  Debug("debug"),
}

/** The release a report belongs to, as the symbol uploads name it: `com.pocketvcr@1.2.0+42`. */
fun releaseName(
  version: String?,
  build: String?,
): String = "com.pocketvcr@${version ?: "unknown"}" + (build?.let { "+$it" } ?: "")
