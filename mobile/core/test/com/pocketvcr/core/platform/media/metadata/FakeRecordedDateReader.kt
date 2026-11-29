package com.pocketvcr.core.platform.media.metadata

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Instant

internal class FakeRecordedDateReader(
  var date: Instant? = null,
  var failure: Exception? = null,
) : RecordedDateReader {
  override suspend fun recordedAt(video: VideoRef): Instant? {
    failure?.let { throw it }
    return date
  }
}
