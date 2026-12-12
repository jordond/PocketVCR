package com.pocketvcr.core.model.crash

/**
 * [reportOnly] starts Sentry to send one report the user asked for while reports are off: no crash, hang or session
 * tracking, no breadcrumbs and no Support ID.
 */
internal data class CrashConfig(
  val dsn: String,
  val release: String,
  val environment: CrashEnvironment,
  val reportOnly: Boolean = false,
)

internal enum class CrashEnvironment(
  val wire: String,
) {
  Production("production"),
  Debug("debug"),
}

/**
 * Names the release as the symbol uploads do: `com.pocketvcr@1.2.0+42`.
 */
internal fun releaseName(
  version: String?,
  build: String?,
): String = "com.pocketvcr@${version ?: "unknown"}" + (build?.let { "+$it" } ?: "")
