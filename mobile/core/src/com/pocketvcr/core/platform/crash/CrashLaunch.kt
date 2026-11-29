package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.CrashConfig
import com.pocketvcr.core.model.crash.CrashEnvironment
import com.pocketvcr.core.model.crash.crashReportsWanted
import com.pocketvcr.core.model.crash.releaseName
import com.pocketvcr.core.platform.app.debugBuild
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

// Not a secret: it can only send events and every installed app carries it. The symbol upload token lives only in CI.
private const val CrashDsn =
  "REDACTED"

internal object CrashLaunch : CrashReports {
  private const val OnKey = "crash_reports_on"
  private const val InDebugBuildsKey = "crash_reports_in_debug_builds"

  private val reporter: CrashReporter get() = platformCrashReporter()

  private val onState = MutableStateFlow(CrashSwitchPrefs.read(OnKey, default = true))
  private val inDebugBuildsState = MutableStateFlow(CrashSwitchPrefs.read(InDebugBuildsKey, default = false))

  @Volatile
  private var release: String? = null

  override val available: Boolean get() = reporter !== NoCrashReporter

  override val on: StateFlow<Boolean> = onState.asStateFlow()

  override val inDebugBuilds: StateFlow<Boolean> = inDebugBuildsState.asStateFlow()

  /**
   * Called first thing at launch.
   */
  fun start(
    version: String?,
    build: String?,
  ) {
    release = releaseName(version, build)
    apply()
  }

  override fun setOn(on: Boolean) {
    CrashSwitchPrefs.write(OnKey, on)
    onState.value = on
    apply()
  }

  override fun setInDebugBuilds(on: Boolean) {
    CrashSwitchPrefs.write(InDebugBuildsKey, on)
    inDebugBuildsState.value = on
    apply()
  }

  override fun sendTestEvent() = reporter.sendTest()

  private fun apply() {
    // Nothing starts before launch has named the release.
    val release = release ?: return
    if (crashReportsWanted(onState.value, debugBuild, inDebugBuildsState.value)) {
      val environment = if (debugBuild) CrashEnvironment.Debug else CrashEnvironment.Production
      reporter.start(CrashConfig(CrashDsn, release, environment))
    } else {
      reporter.stop()
    }
  }
}

/**
 * Read at launch before DataStore opens: SharedPreferences on Android, NSUserDefaults on iOS, memory elsewhere.
 */
internal expect object CrashSwitchPrefs {
  fun read(
    key: String,
    default: Boolean,
  ): Boolean

  fun write(
    key: String,
    value: Boolean,
  )
}
