package com.pocketvcr.core.platform.media.copies

import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.HeldCopy
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.video.isWholeCopyOf
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.infoOrNull
import com.pocketvcr.core.platform.video.VideoDownloads
import kotlin.time.Duration

/**
 * Found with nothing made and nothing fetched.
 */
internal sealed interface FoundVideo {
  data class Copied(
    val copy: HeldCopy,
  ) : FoundVideo

  data class Uncopied(
    val length: Duration,
  ) : FoundVideo

  data object Unread : FoundVideo
}

/**
 * Finds [part]'s stored copy only if it plays and is as long as the video, so a ready mark, a half-made
 * file or one cut short is never trusted. Without one, measures the video when it is on the device. Reads
 * the video once. A video off the device is not fetched, since the copy is what plays: see [heldOffDevice].
 * A video that does not read, as one deleted, is found by its copy the same way.
 */
internal suspend fun TapeCopies.found(
  part: TapePart,
  prober: VideoProber,
  downloads: VideoDownloads,
): FoundVideo {
  if (downloads.pending(part.video) != null) {
    return heldOffDevice(part, prober)?.let(FoundVideo::Copied) ?: FoundVideo.Unread
  }
  val info =
    prober.infoOrNull(part.video)
      ?: return heldOffDevice(part, prober)?.let(FoundVideo::Copied) ?: FoundVideo.Unread
  val copy = find(part.video, info)?.let { checked(it, info.duration, prober) }
  return copy?.let(FoundVideo::Copied) ?: FoundVideo.Uncopied(info.duration)
}

internal suspend fun TapeCopies.held(
  part: TapePart,
  prober: VideoProber,
  downloads: VideoDownloads,
): HeldCopy? = (found(part, prober, downloads) as? FoundVideo.Copied)?.copy

/**
 * Finds the copy the platform names without reading the video, probed as any copy is and held to the
 * part's stored length, which the video measured when its copy was made.
 */
internal suspend fun TapeCopies.heldOffDevice(
  part: TapePart,
  prober: VideoProber,
): HeldCopy? = storedFor(part.video)?.let { checked(it, part.sourceLength, prober) }

private suspend fun checked(
  file: VideoRef,
  length: Duration,
  prober: VideoProber,
): HeldCopy? {
  val copy = prober.infoOrNull(file) ?: return null
  return if (copy.isWholeCopyOf(length)) HeldCopy(file, copy.displaySize, length) else null
}
