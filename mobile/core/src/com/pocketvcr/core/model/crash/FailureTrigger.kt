package com.pocketvcr.core.model.crash

internal enum class FailureTrigger(
  val wire: String,
) {
  Playback("playback"),
  Export("export"),
  Import("import"),
}
