package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.CrashConfig
import com.pocketvcr.core.model.crash.CrashEnvironment
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.crash.crashReportsWanted
import com.pocketvcr.core.model.crash.releaseName
import com.pocketvcr.core.platform.app.BuildConfig
import com.pocketvcr.core.platform.app.debugBuild
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

internal object CrashLaunch : CrashReports {
  private const val OnKey = "crash_reports_on"
  private const val InDebugBuildsKey = "crash_reports_in_debug_builds"

  // A build given no DSN (`PVCR_SENTRY_DSN`) reports nothing, and Settings offers no switch.
  private val reporter: CrashReporter
    get() = if (BuildConfig.SentryDsn.isEmpty()) NoCrashReporter else platformCrashReporter()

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

  override fun sendReport(failure: MediaFailure) {
    val release = release ?: return
    if (wanted) return reporter.captureReport(failure)
    // Stopping closes the SDK, which sends what it holds first.
    reporter.start(config(release))
    reporter.captureReport(failure)
    reporter.stop()
  }

  private val wanted: Boolean
    get() = crashReportsWanted(onState.value, debugBuild, inDebugBuildsState.value)

  private fun config(release: String): CrashConfig {
    val environment = if (debugBuild) CrashEnvironment.Debug else CrashEnvironment.Production
    return CrashConfig(BuildConfig.SentryDsn, release, environment)
  }

  private fun apply() {
    // Nothing starts before launch has named the release.
    val release = release ?: return
    if (wanted) reporter.start(config(release)) else reporter.stop()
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
