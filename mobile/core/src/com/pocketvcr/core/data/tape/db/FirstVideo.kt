package com.pocketvcr.core.data.tape.db

/**
 * Holds what a tape takes from its first video, in [TapeEntity]'s stored forms. [recordedAt] is in
 * milliseconds since the epoch.
 */
internal class FirstVideo(
  val frame: String,
  val provisional: Boolean,
  val recordedAt: Long?,
)
