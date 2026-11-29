package com.pocketvcr.core.platform.crash

internal actual fun platformCrashReporter(): CrashReporter = NoCrashReporter

/**
 * Desktop and web send nothing, so the switches only hold for the session.
 */
internal actual object CrashSwitchPrefs {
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
