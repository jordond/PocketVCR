package com.pocketvcr.feature.library.data.db

/** What a tape takes from the video that is first on it, as it is stored. */
internal class FirstVideo(
  val frame: String,
  val provisional: Boolean,
  /** Milliseconds since the epoch, null when the recording day is not known. */
  val recordedAt: Long?,
)
