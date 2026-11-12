package app.bekindrewind.core.platform.media

import app.bekindrewind.core.domain.tape.VideoRef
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
