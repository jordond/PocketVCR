package com.pocketvcr.core.platform.crash

import android.content.Context
import android.os.Build
import androidx.startup.Initializer
import io.github.vinceglb.filekit.initializer.FileKitInitializer

/** The application context, set by [CrashReportingInitializer] before anything here is read. */
@Volatile
internal var crashContext: Context? = null

private fun context(): Context = checkNotNull(crashContext) { "CrashReportingInitializer has not run" }

internal actual object CrashSwitchStore {
  private const val File = "crash_reports"

  private val preferences get() = context().getSharedPreferences(File, Context.MODE_PRIVATE)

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
 * Starts crash reporting as the process starts, before any activity. It is an App Startup
 * initializer rather than an Application class: Play's integrity protection replaces the
 * application class in the builds it delivers.
 */
class CrashReportingInitializer : Initializer<Unit> {
  override fun create(context: Context) {
    crashContext = context.applicationContext
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    val build =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        info.longVersionCode
      } else {
        @Suppress("DEPRECATION")
        info.versionCode.toLong()
      }
    CrashLaunch.start(version = info.versionName, build = build.toString())
  }

  // FileKit holds the context that debugBuild reads.
  override fun dependencies(): List<Class<out Initializer<*>>> = listOf(FileKitInitializer::class.java)
}
