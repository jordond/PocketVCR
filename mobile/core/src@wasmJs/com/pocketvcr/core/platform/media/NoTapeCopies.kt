package com.pocketvcr.core.platform.media

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.VideoKey
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Web has no storage to keep a copy in, so the deck plays the video itself. */
@ContributesBinding(AppScope::class)
@Inject
internal class NoTapeCopies : TapeCopies {
  override suspend fun find(
    video: VideoRef,
    info: VideoInfo,
  ): VideoRef? = null

  override fun make(
    video: VideoRef,
    info: VideoInfo,
  ): Flow<ExportProgress> = flowOf(ExportProgress.Finished(video))

  override suspend fun holds(video: VideoRef): Boolean = true

  override suspend fun storedFor(video: VideoRef): VideoRef? = null

  override suspend fun delete(video: VideoRef) = Unit

  override suspend fun deleteAllExcept(videos: Set<VideoKey>) = Unit
}
