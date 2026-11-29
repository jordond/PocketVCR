package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.frameOf
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.infoOrNull
import com.pocketvcr.core.platform.media.metadata.RecordedDateReader
import com.pocketvcr.core.platform.media.metadata.recordedAtOrNull
import com.pocketvcr.core.platform.video.VideoDownloads
import dev.zacsweers.metro.Inject

/**
 * [frame] is null when the video's shape is not known yet.
 */
internal class ReadVideo(
  val part: NewPart,
  val frame: PictureRatio?,
)

/**
 * Reads a video that is not on the device as unread, so the takeover can show its download. Its preparing, which
 * starts as the tape is stored, finds out whether it plays. Its shape is what the platform says of it, which stands for
 * the frame only: the part's own size is read when the video is.
 */
@Inject
internal class NewPartReader(
  private val prober: VideoProber,
  private val reader: RecordedDateReader,
  private val downloads: VideoDownloads,
) {
  /**
   * Null when the video cannot be read.
   */
  suspend fun read(video: VideoRef): ReadVideo? {
    val recordedAt = reader.recordedAtOrNull(video)
    downloads.pending(video)?.let { pending ->
      return ReadVideo(NewPart(video, pending.duration, recordedAt), frameOf(pending.displaySize))
    }
    val info = prober.infoOrNull(video) ?: return null
    return ReadVideo(NewPart(video, info.duration, recordedAt, info.displaySize), frameOf(info.displaySize))
  }
}
