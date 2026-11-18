package com.pocketvcr.core.platform.files

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.VideoRef
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Duration

/** A video that is not on the device, with what is known of it before it is downloaded. */
@Immutable
data class PendingVideo(
  val duration: Duration,
  /** The picture as it is shown, rotation applied, null when the platform does not say. */
  val displaySize: IntSize? = null,
)

@Immutable
sealed interface DownloadProgress {
  data class Running(
    val fraction: Float,
  ) : DownloadProgress

  data object Finished : DownloadProgress

  data object Failed : DownloadProgress
}

/** Fetches a video that is not on the device, which on iOS is one that is only in iCloud. */
interface VideoDownloads {
  /** Null when [video] is on the device, or is gone, so there is nothing to wait for. */
  suspend fun pending(video: VideoRef): PendingVideo?

  /**
   * Downloads [video] while the flow is collected, ending in [DownloadProgress.Finished] or
   * [DownloadProgress.Failed]. Cancelling the collector cancels the download.
   */
  fun download(video: VideoRef): Flow<DownloadProgress>
}

internal object NoVideoDownloads : VideoDownloads {
  override suspend fun pending(video: VideoRef): PendingVideo? = null

  override fun download(video: VideoRef): Flow<DownloadProgress> = flowOf(DownloadProgress.Finished)
}

internal expect fun platformVideoDownloads(): VideoDownloads

@BindingContainer
@ContributesTo(AppScope::class)
internal object VideoDownloadsModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideVideoDownloads(): VideoDownloads = platformVideoDownloads()
}
