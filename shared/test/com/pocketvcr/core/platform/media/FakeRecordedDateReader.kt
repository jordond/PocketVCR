package com.pocketvcr.core.platform.media

import com.pocketvcr.core.domain.tape.VideoRef
import kotlin.time.Instant

class FakeRecordedDateReader(
  var date: Instant? = null,
  var failure: Exception? = null,
) : RecordedDateReader {
  override suspend fun recordedAt(video: VideoRef): Instant? {
    failure?.let { throw it }
    return date
  }
}
