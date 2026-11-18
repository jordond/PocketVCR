package com.pocketvcr.core.platform.files

import com.pocketvcr.core.domain.tape.VideoRef
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Every video is on the device unless a test names it in [pending]. A download replays [script],
 * or follows [live] when a test sets that to step it by hand and close it. A video that finishes
 * is on the device from then on.
 */
class FakeVideoDownloads : VideoDownloads {
  val pending = mutableMapOf<VideoRef, PendingVideo>()
  val downloaded = mutableListOf<VideoRef>()
  var script: List<DownloadProgress> = listOf(DownloadProgress.Finished)
  var live: Channel<DownloadProgress>? = null

  /** How many downloads are running now. */
  var running = 0
    private set

  /** The videos that were asked about, in order, one for each asking. */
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
