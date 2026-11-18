package com.pocketvcr.core.platform.media

import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.OwnKeyVideoIdentity
import com.pocketvcr.core.platform.files.VideoIdentity
import com.pocketvcr.core.platform.files.VideoKey
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Keeps copies in memory, one for each video key. Making one finishes at once, replays [script]
 * when a test sets it, or follows [live] when a test sets that to step a copy by hand and close it.
 */
class FakeTapeCopies(
  private val identity: VideoIdentity = OwnKeyVideoIdentity,
) : TapeCopies {
  /** The stored copies, by the video's key, with the stamp each was made at. */
  val stored = mutableMapOf<VideoKey, Pair<CopyStamp, VideoRef>>()
  val made = mutableListOf<VideoRef>()
  val deleted = mutableListOf<VideoRef>()
  var spared: Set<VideoKey>? = null
  var script: List<ExportProgress>? = null
  var live: Channel<ExportProgress>? = null

  /** How many copies are being made now. */
  var making = 0
    private set

  fun keyOf(video: VideoRef): VideoKey = identity.key(video)

  fun copyOf(video: VideoRef): VideoRef = VideoRef.File("copy-${keyOf(video).value}.mp4")

  /** Puts a copy in storage, as one made earlier. */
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

  override suspend fun holds(video: VideoRef): Boolean = has(video)

  override suspend fun storedFor(video: VideoRef): VideoRef? = stored[keyOf(video)]?.second

  override suspend fun delete(video: VideoRef) {
    deleted += video
    stored -= keyOf(video)
  }

  override suspend fun deleteAllExcept(videos: Set<VideoKey>) {
    spared = videos
    stored.keys.retainAll(videos)
  }
}
