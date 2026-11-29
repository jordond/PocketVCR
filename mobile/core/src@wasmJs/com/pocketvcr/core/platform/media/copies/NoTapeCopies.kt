package com.pocketvcr.core.platform.media.copies

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.video.VideoInfo
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ExportProgress
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Web has no storage to keep a copy in, so the picked file stands for its own copy, as one already made.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class NoTapeCopies : TapeCopies {
  override suspend fun find(
    video: VideoRef,
    info: VideoInfo,
  ): VideoRef = video

  override fun make(
    video: VideoRef,
    info: VideoInfo,
  ): Flow<ExportProgress> = flowOf(ExportProgress.Finished(video))

  override suspend fun holds(video: VideoRef): Boolean = true

  override suspend fun storedFor(video: VideoRef): VideoRef = video

  override suspend fun delete(video: VideoRef) = Unit

  override suspend fun deleteAllExcept(videos: Set<VideoKey>) = Unit
}
