package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.frameOf
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.RecordedDateReader
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.recordedAtOrNull
import dev.zacsweers.metro.Inject

internal class ReadVideo(
  val part: NewPart,
  /** Null when the video's shape is not known yet. */
  val frame: PictureRatio?,
)

/**
 * A video that is not on the device is read unread, so the takeover can show its download
 *. Its preparing, which starts as the tape is stored, finds out whether it plays. Its shape is
 * what the platform says of it, which stands for the frame only: the part's own size is read when
 * the video is.
 */
@Inject
internal class NewPartReader(
  private val prober: VideoProber,
  private val reader: RecordedDateReader,
  private val downloads: VideoDownloads,
) {
  /** Null when the video cannot be read. */
  suspend fun read(video: VideoRef): ReadVideo? {
    val recordedAt = reader.recordedAtOrNull(video)
    downloads.pending(video)?.let { pending ->
      return ReadVideo(NewPart(video, pending.duration, recordedAt), frameOf(pending.displaySize))
    }
    val info = (prober.probe(video) as? ProbeOutcome.Playable)?.info ?: return null
    return ReadVideo(NewPart(video, info.duration, recordedAt, info.displaySize), frameOf(info.displaySize))
  }
}
