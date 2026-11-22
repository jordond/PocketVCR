package com.pocketvcr.core.domain.app

import kotlin.jvm.JvmInline

/** The app's version as its platform names it. */
@JvmInline
value class AppVersion(
  val value: String,
)

/**
 * The build number, as the store counts builds: android's version code, ios's bundle version. Only
 * whole numbers are builds; [parse] reads one at the edge where the platform gives it.
 */
@JvmInline
value class AppBuild private constructor(
  val value: String,
) {
  companion object {
    /** [text] as a build, or null when it is not a whole number. */
    fun parse(text: String?): AppBuild? =
      text?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.let(::AppBuild)
  }
}

enum class AppPlatform { Android, Ios, Desktop, Web }
