package com.pocketvcr.core.platform.crash

import android.content.Context
import androidx.startup.Initializer
import com.pocketvcr.core.platform.app.AppContext
import com.pocketvcr.core.platform.app.buildNumber
import io.github.vinceglb.filekit.initializer.FileKitInitializer

internal actual object CrashSwitchPrefs {
  private const val File = "crash_reports"

  private val preferences get() = AppContext.context.getSharedPreferences(File, Context.MODE_PRIVATE)

  actual fun read(
    key: String,
    default: Boolean,
  ): Boolean = preferences.getBoolean(key, default)

  actual fun write(
    key: String,
    value: Boolean,
  ) {
    preferences.edit().putBoolean(key, value).apply()
  }
}

/**
 * An App Startup initializer: Play's integrity protection replaces the Application class in the builds it delivers.
 */
class CrashReportingInitializer : Initializer<Unit> {
  override fun create(context: Context) {
    AppContext.hold(context)
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    CrashLaunch.start(version = info.versionName, build = info.buildNumber.toString())
  }

  /**
   * Only sets the order: FileKit starts before crash reporting.
   */
  override fun dependencies(): List<Class<out Initializer<*>>> = listOf(FileKitInitializer::class.java)
}
