package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

internal actual fun platformVideoAccess(io: CoroutineDispatcher): VideoAccess = FileVideos(io)

private class FileVideos(
  private val io: CoroutineDispatcher,
) : VideoAccess {
  override fun keep(video: VideoRef) = Unit

  override suspend fun missing(videos: List<VideoRef>): Set<VideoRef> =
    withContext(io) {
      videos.filterTo(mutableSetOf()) { it is VideoRef.File && !File(it.path).exists() }
    }
}
