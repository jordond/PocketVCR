package com.pocketvcr.core.platform.media

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Web has no storage to keep a copy in, so the deck plays the video itself. */
@ContributesBinding(AppScope::class)
@Inject
internal class NoTapeCopies : TapeCopies {
  override suspend fun find(tape: TapeId): VideoRef? = null

  override fun make(
    tape: TapeId,
    video: VideoRef,
    info: VideoInfo,
  ): Flow<ExportProgress> = flowOf(ExportProgress.Finished(video))

  override suspend fun delete(tape: TapeId) = Unit

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) = Unit
}
