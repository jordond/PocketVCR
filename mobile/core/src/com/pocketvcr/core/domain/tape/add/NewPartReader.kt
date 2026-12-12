package com.pocketvcr.core.domain.tape.add

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.crash.source
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.frameOf
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.metadata.RecordedDateReader
import com.pocketvcr.core.platform.media.metadata.recordedAtOrNull
import com.pocketvcr.core.platform.video.VideoDownloads
import dev.zacsweers.metro.Inject

private val Log = Logger.withTag("NewPartReader")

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
    val info =
      when (val probed = prober.probe(video)) {
        is ProbeOutcome.Playable -> {
          probed.info
        }
        is ProbeOutcome.Unplayable -> {
          Log.w { "Could not read a picked video: ${probed.error}, from ${video.source}" }
          return null
        }
      }
    return ReadVideo(NewPart(video, info.duration, recordedAt, info.displaySize), frameOf(info.displaySize))
  }
}
