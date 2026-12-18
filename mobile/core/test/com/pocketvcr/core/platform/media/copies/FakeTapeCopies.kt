package com.pocketvcr.core.platform.media.copies

import com.pocketvcr.core.model.tape.video.VideoInfo
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.video.OwnKeyVideoIdentity
import com.pocketvcr.core.platform.video.VideoIdentity
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Making a copy finishes at once, replays [script] when set, or follows [live] when a test steps it by hand.
 */
internal class FakeTapeCopies(
  private val identity: VideoIdentity = OwnKeyVideoIdentity,
) : TapeCopies {
  val stored = mutableMapOf<VideoKey, Pair<CopyStamp, VideoRef>>()
  val made = mutableListOf<VideoRef>()
  val deleted = mutableListOf<VideoRef>()
  var spared: Set<VideoKey>? = null
  var script: List<ExportProgress>? = null
  var live: Channel<ExportProgress>? = null

  /**
   * Videos whose stamp no longer matches the name of their stored copy, as when the video's id was given to another
   * video: [holds] and [storedFor] miss the copy, as the real copies do.
   */
  var restamped: Set<VideoRef> = emptySet()

  var making = 0
    private set

  fun keyOf(video: VideoRef): VideoKey = identity.key(video)

  fun copyOf(video: VideoRef): VideoRef = VideoRef.File("copy-${keyOf(video).value}.mp4")

  /**
   * As one made earlier.
   */
  fun store(
    video: VideoRef,
    info: VideoInfo,
    copy: VideoRef = copyOf(video),
  ) {
    stored[keyOf(video)] = info.copyStamp() to copy
  }

  fun has(video: VideoRef): Boolean = keyOf(video) in stored

  override suspend fun find(
    video: VideoRef,
    info: VideoInfo,
  ): VideoRef? = stored[keyOf(video)]?.takeIf { it.first == info.copyStamp() }?.second

  override fun make(
    video: VideoRef,
    info: VideoInfo,
  ): Flow<ExportProgress> =
    flow {
      made += video
      making++
      stored -= keyOf(video)
      try {
        val steps = live?.receiveAsFlow() ?: (script ?: listOf(ExportProgress.Finished(copyOf(video)))).asFlow()
        steps.collect { progress ->
          if (progress is ExportProgress.Finished) stored[keyOf(video)] = info.copyStamp() to progress.output
          emit(progress)
        }
      } finally {
        making--
      }
    }

  override suspend fun holds(video: VideoRef): Boolean = storedFor(video) != null

  override suspend fun storedFor(video: VideoRef): VideoRef? =
    if (video in restamped) null else stored[keyOf(video)]?.second

  override suspend fun delete(video: VideoRef) {
    deleted += video
    stored -= keyOf(video)
  }

  override suspend fun deleteAllExcept(videos: Set<VideoKey>) {
    spared = videos
    stored.keys.retainAll(videos)
  }
}
