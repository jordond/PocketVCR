package com.pocketvcr.core.platform.media.metadata

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.time.Instant

private val Log = Logger.withTag("RecordedDateReader")

/**
 * filmstrip's probe does not report the recorded day.
 */
internal fun interface RecordedDateReader {
  /**
   * Null when the video does not say or the platform cannot read it.
   */
  suspend fun recordedAt(video: VideoRef): Instant?
}

/**
 * A reader that throws counts as not knowing.
 */
internal suspend fun RecordedDateReader.recordedAtOrNull(video: VideoRef): Instant? =
  nullOnFailure(Log, "Could not read when a video was recorded", Severity.Debug) { recordedAt(video) }

internal expect fun platformRecordedDateReader(io: CoroutineDispatcher): RecordedDateReader

@BindingContainer
@ContributesTo(AppScope::class)
internal object RecordedDateReaderBindings {
  @Provides
  fun provideRecordedDateReader(
    @IoDispatcher io: CoroutineDispatcher,
  ): RecordedDateReader = platformRecordedDateReader(io)
}
