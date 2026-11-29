package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Keeps every video on the device unless a test names it in [pending]. A download replays [script], or
 * follows [live] when a test steps it by hand. A finished video is on the device from then on.
 */
internal class FakeVideoDownloads : VideoDownloads {
  val pending = mutableMapOf<VideoRef, PendingVideo>()
  val downloaded = mutableListOf<VideoRef>()
  var script: List<DownloadProgress> = listOf(DownloadProgress.Finished)
  var live: Channel<DownloadProgress>? = null

  var running = 0
    private set

  /**
   * One for each asking, in order.
   */
  val asked = mutableListOf<VideoRef>()

  override suspend fun pending(video: VideoRef): PendingVideo? {
    asked += video
    return pending[video]
  }

  override fun download(video: VideoRef): Flow<DownloadProgress> =
    flow {
      running++
      try {
        (live?.receiveAsFlow() ?: script.asFlow()).collect { progress ->
          if (progress == DownloadProgress.Finished) {
            pending -= video
            downloaded += video
          }
          emit(progress)
        }
      } finally {
        running--
      }
    }
}
