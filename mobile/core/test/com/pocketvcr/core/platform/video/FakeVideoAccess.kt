package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CompletableDeferred

internal class FakeVideoAccess : VideoAccess {
  var gone: Set<VideoRef> = emptySet()

  var limited = false

  val kept = mutableListOf<VideoRef>()

  val forgotten = mutableListOf<VideoRef>()

  /**
   * Null before any sweep.
   */
  var spared: List<VideoRef>? = null

  val asked = mutableListOf<List<VideoRef>>()

  /**
   * [missing] waits for it before it answers, as a slow look through the library would.
   */
  var hold: CompletableDeferred<Unit>? = null

  override fun keep(video: VideoRef) {
    kept += video
  }

  override suspend fun forget(video: VideoRef) {
    forgotten += video
  }

  override suspend fun forgetAllExcept(videos: List<VideoRef>) {
    spared = videos
  }

  override fun libraryLimited(): Boolean = limited

  override fun mayBeOutsideSelection(video: VideoRef): Boolean =
    video is VideoRef.Asset || (video is VideoRef.Uri && isMediaStoreVideo(video.uri))

  override suspend fun missing(videos: List<VideoRef>): Set<VideoRef> {
    asked += videos
    hold?.await()
    return videos.filter { it in gone }.toSet()
  }
}
