package com.pocketvcr.core.platform.app

import android.content.Context
import com.pocketvcr.core.platform.crash.CrashReportingInitializer

/**
 * Hands the application context to adapters the graph builds with no Android entry point. Set by
 * [CrashReportingInitializer] as the process starts, so reading [context] before that is a bug and throws.
 */
internal object AppContext {
  @Volatile
  private var held: Context? = null

  val context: Context get() = checkNotNull(held) { "CrashReportingInitializer has not run" }

  fun hold(context: Context) {
    held = context.applicationContext
  }
}
