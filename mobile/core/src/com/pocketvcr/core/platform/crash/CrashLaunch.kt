package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.domain.crash.CrashConfig
import com.pocketvcr.core.domain.crash.CrashEnvironment
import com.pocketvcr.core.domain.crash.CrashReporter
import com.pocketvcr.core.domain.crash.CrashReports
import com.pocketvcr.core.domain.crash.crashReportsWanted
import com.pocketvcr.core.domain.crash.releaseName
import com.pocketvcr.core.platform.app.debugBuild
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

/**
 * The project's DSN. It can only send events, and every installed app carries it, so it is not a
 * secret. The token that uploads symbols is, and lives only in CI.
 */
internal const val CrashDsn =
  "REDACTED"

/** Starts reporting at launch when the switches say so, and starts or stops it when they change. */
internal object CrashLaunch : CrashReports {
  private const val OnKey = "crash_reports_on"
  private const val InDebugBuildsKey = "crash_reports_in_debug_builds"

  private val reporter: CrashReporter get() = platformCrashReporter()

  private val onState = MutableStateFlow(CrashSwitchStore.read(OnKey, default = true))
  private val inDebugBuildsState = MutableStateFlow(CrashSwitchStore.read(InDebugBuildsKey, default = false))

  @Volatile
  private var release: String? = null

  override val available: Boolean get() = reporter !== NoCrashReporter

  override val on: StateFlow<Boolean> = onState.asStateFlow()

  override val inDebugBuilds: StateFlow<Boolean> = inDebugBuildsState.asStateFlow()

  /** Called first thing at launch, with the app's version and build as the platform reads them. */
  fun start(
    version: String?,
    build: String?,
  ) {
    release = releaseName(version, build)
    apply()
  }

  override fun setOn(on: Boolean) {
    CrashSwitchStore.write(OnKey, on)
    onState.value = on
    apply()
  }

  override fun setInDebugBuilds(on: Boolean) {
    CrashSwitchStore.write(InDebugBuildsKey, on)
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
 * Where the switches are kept: a small store of their own that launch can read at once, before
 * DataStore has been opened. SharedPreferences on Android, NSUserDefaults on iOS, memory elsewhere.
 */
internal expect object CrashSwitchStore {
  fun read(
    key: String,
    default: Boolean,
  ): Boolean

  fun write(
    key: String,
    value: Boolean,
  )
}
