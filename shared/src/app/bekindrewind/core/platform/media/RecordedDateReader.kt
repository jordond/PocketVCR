package app.bekindrewind.core.platform.media

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.VideoRef
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.CancellationException
import kotlin.time.Instant

/** Reads the day a video was recorded, which filmstrip's probe does not report. */
fun interface RecordedDateReader {
  /** Null when the video does not say, or the platform cannot read it. */
  suspend fun recordedAt(video: VideoRef): Instant?
}

/** [RecordedDateReader.recordedAt], with a reader that throws taken as not knowing. */
suspend fun RecordedDateReader.recordedAtOrNull(video: VideoRef): Instant? =
  try {
    recordedAt(video)
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (_: Exception) {
    null
  }

internal expect fun platformRecordedDateReader(): RecordedDateReader

@BindingContainer
@ContributesTo(AppScope::class)
internal object RecordedDateReaderModule {
  @Provides
  fun provideRecordedDateReader(): RecordedDateReader = platformRecordedDateReader()
}
