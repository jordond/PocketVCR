package com.pocketvcr.core.model.app

import kotlin.jvm.JvmInline

/**
 * Counts builds as the store does: Android's version code, iOS's bundle version. Only whole numbers are
 * builds, and [parse] reads one at the edge where the platform gives it.
 */
@JvmInline
internal value class AppBuild private constructor(
  val value: String,
) {
  companion object {
    fun parse(text: String?): AppBuild? =
      text?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.let(::AppBuild)
  }
}
