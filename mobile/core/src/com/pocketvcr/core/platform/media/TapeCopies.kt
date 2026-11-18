package com.pocketvcr.core.platform.media

import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.VideoKey
import kotlinx.coroutines.flow.Flow
import kotlin.jvm.JvmInline

/**
 * What tells a copy that the video it was made from has changed. The length is rounded to
 * the frame grid, since two probes of one video can differ by a millisecond and a copy that
 * another tape is playing must not be thrown away for that.
 */
@JvmInline
value class CopyStamp(
  val value: String,
)

fun VideoInfo.copyStamp(): CopyStamp =
  CopyStamp("${FrameGrid.frameCount(duration)}f-${displaySize.width}x${displaySize.height}")

/**
 * The copies the deck plays in place of a video, one for each video and kept in the
 * app's storage until no tape on the shelf holds that video. A copy is of the whole video and
 * belongs to it, so every tape that holds the video shares the copy and a trim is never in it.
 *
 * A copy is found by the video's [VideoKey], which is the same for every way of reaching one
 * video, and by its [CopyStamp]. A kept copy of a pick (`VideoRef.Kept`) has a key of its own that
 * no other video has, so its copy is never shared and goes with it.
 */
interface TapeCopies {
  /**
   * The copy stored for [video] as it is now (its [info] and whatever the platform can tell of the
   * file), or null when there is none or it was made from a video that has since changed. A copy
   * that is still being made is not found.
   */
  suspend fun find(
    video: VideoRef,
    info: VideoInfo,
  ): VideoRef?

  /**
   * Makes the copy of [video] in [CopyFormat] while the flow is collected, ending in
   * [ExportProgress.Finished] with the copy or in [ExportProgress.Failed]. A copy that fails or
   * is cancelled leaves nothing behind. It is written aside and put in place when it is whole, and
   * only then are copies of an earlier version of the video deleted. When another caller is
   * making the same copy, this waits for it and finishes with that copy.
   */
  fun make(
    video: VideoRef,
    info: VideoInfo,
  ): Flow<ExportProgress>

  /**
   * Whether a whole copy of [video] is stored that was made from the video as the platform tells it
   * now (its size and modified time), so a video edited since has none. The length is not checked,
   * since that needs a probe. It reads nothing of the video itself.
   */
  suspend fun holds(video: VideoRef): Boolean

  /** The copy [holds] speaks of, or null: found by the video's key and what the platform tells of it now, never by reading it. */
  suspend fun storedFor(video: VideoRef): VideoRef?

  /**
   * Deletes every whole copy of [video], whatever it was made from, and a half-written one when
   * nothing is making it. A copy being made now is left to finish or be cancelled.
   */
  suspend fun delete(video: VideoRef)

  /**
   * Deletes every stored copy, whole or half-written, of a video not in [videos], and a
   * half-written copy of one in [videos]. Every file of a video whose copy is being made now is
   * left, whether or not the video is in [videos].
   */
  suspend fun deleteAllExcept(videos: Set<VideoKey>)
}
