package com.pocketvcr.core.platform.media.copies

import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.video.VideoInfo
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ExportProgress
import kotlinx.coroutines.flow.Flow
import kotlin.jvm.JvmInline

/**
 * Rounds to the frame grid: two probes can differ by a millisecond, and a playing copy must not go for that.
 */
@JvmInline
internal value class CopyStamp(
  val value: String,
)

internal fun VideoInfo.copyStamp(): CopyStamp =
  CopyStamp("${FrameGrid.frameCount(duration)}f-${displaySize.width}x${displaySize.height}")

/**
 * Holds one copy per video, of the whole video, shared by every tape holding it and kept until none does.
 * A kept pick's key (`VideoRef.Kept`) is its own, so its copy is never shared.
 */
internal interface TapeCopies {
  /**
   * Null when there is none, it is still being made, or the video has changed since.
   */
  suspend fun find(
    video: VideoRef,
    info: VideoInfo,
  ): VideoRef?

  /**
   * Makes the copy of [video] while collected, ending in [ExportProgress.Finished] or
   * [ExportProgress.Failed]. A failed or cancelled copy leaves nothing behind. It is written aside and put
   * in place whole, and only then are copies of an earlier version deleted. A second caller for the same
   * copy waits and finishes with it.
   */
  fun make(
    video: VideoRef,
    info: VideoInfo,
  ): Flow<ExportProgress>

  /**
   * Reads only the file's size and modified time, never the video. The length is not checked.
   */
  suspend fun holds(video: VideoRef): Boolean

  /**
   * Finds the copy [holds] checks for, or null, without reading the video.
   */
  suspend fun storedFor(video: VideoRef): VideoRef?

  /**
   * Spares a half-written copy something is making, which is left to finish or be cancelled.
   */
  suspend fun delete(video: VideoRef)

  /**
   * Also deletes every half-written copy, except the files of a copy being made now.
   */
  suspend fun deleteAllExcept(videos: Set<VideoKey>)
}
