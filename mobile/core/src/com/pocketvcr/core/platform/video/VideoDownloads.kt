package com.pocketvcr.core.platform.video

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Duration

@Immutable
internal data class PendingVideo(
  val duration: Duration,
  /**
   * Rotation applied. Null when the platform does not say.
   */
  val displaySize: IntSize? = null,
)

@Immutable
internal sealed interface DownloadProgress {
  data class Running(
    val fraction: Float,
  ) : DownloadProgress

  data object Finished : DownloadProgress

  data object Failed : DownloadProgress
}

/**
 * On iOS a video not on the device is one only in iCloud.
 */
internal interface VideoDownloads {
  /**
   * Null when [video] is on the device or gone, so there is nothing to wait for.
   */
  suspend fun pending(video: VideoRef): PendingVideo?

  /**
   * Ends in [DownloadProgress.Finished] or [DownloadProgress.Failed]. Cancelling the collector cancels the download.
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
internal object VideoDownloadsBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideVideoDownloads(): VideoDownloads = platformVideoDownloads()
}
