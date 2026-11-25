package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.domain.crash.CrashReporter

internal actual fun platformCrashReporter(): CrashReporter = NoCrashReporter

/** Desktop and web send nothing, so the switches only need to hold for the session. */
internal actual object CrashSwitchStore {
  private val values = mutableMapOf<String, Boolean>()

  actual fun read(
    key: String,
    default: Boolean,
  ): Boolean = values[key] ?: default

  actual fun write(
    key: String,
    value: Boolean,
  ) {
    values[key] = value
  }
}
