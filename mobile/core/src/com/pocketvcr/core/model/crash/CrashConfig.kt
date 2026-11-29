package com.pocketvcr.core.model.crash

internal data class CrashConfig(
  val dsn: String,
  val release: String,
  val environment: CrashEnvironment,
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
