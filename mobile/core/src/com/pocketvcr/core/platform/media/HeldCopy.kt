package com.pocketvcr.core.platform.media

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.VideoDownloads
import kotlin.time.Duration

/**
 * A stored copy that was found, plays and is whole: the file, the picture size it plays at,
 * and the [length] of the video it is of, which a part played from it is fitted to.
 */
data class HeldCopy(
  val file: VideoRef,
  val size: IntSize,
  val length: Duration,
) {
  fun playing(part: TapePart): PartToPlay = PartToPlay.copy(part, file, size, length)
}

/** What is found of a part's video with nothing made and nothing fetched. */
sealed interface FoundVideo {
  /** Its stored copy, which plays and is whole. */
  data class Copied(
    val copy: HeldCopy,
  ) : FoundVideo

  /** No copy that plays, and a video that is on the device and now measures [length]. */
  data class Uncopied(
    val length: Duration,
  ) : FoundVideo

  /** No copy that plays, and a video that is not on the device or does not read. */
  data object Unread : FoundVideo
}

/**
 * The copy stored for [part]'s video as it is now, and only if it plays and is as long as the
 * video, so a ready mark, a half-made file or one cut short is never trusted. Without one, how long
 * the video measures when it is on the device. The video is asked for and read once.
 *
 * A video that is not on the device is not fetched to find its copy, since the copy is what plays:
 * see [heldOffDevice].
 */
suspend fun TapeCopies.found(
  part: TapePart,
  prober: VideoProber,
  downloads: VideoDownloads,
): FoundVideo {
  if (downloads.pending(part.video) != null) {
    return heldOffDevice(part, prober)?.let(FoundVideo::Copied) ?: FoundVideo.Unread
  }
  val info = (prober.probe(part.video) as? ProbeOutcome.Playable)?.info ?: return FoundVideo.Unread
  val copy = find(part.video, info)?.let { checked(it, info.duration, prober) }
  return copy?.let(FoundVideo::Copied) ?: FoundVideo.Uncopied(info.duration)
}

/** The copy [found] finds, or null when there is none. */
suspend fun TapeCopies.held(
  part: TapePart,
  prober: VideoProber,
  downloads: VideoDownloads,
): HeldCopy? = (found(part, prober, downloads) as? FoundVideo.Copied)?.copy

/**
 * The copy of a video the caller knows is not on the device: the one the platform names without
 * reading the video, probed as any copy is, and held to the length stored for the part, which is
 * what the video measured when its copy was made.
 */
suspend fun TapeCopies.heldOffDevice(
  part: TapePart,
  prober: VideoProber,
): HeldCopy? = storedFor(part.video)?.let { checked(it, part.sourceLength, prober) }

private suspend fun checked(
  file: VideoRef,
  length: Duration,
  prober: VideoProber,
): HeldCopy? {
  val copy = (prober.probe(file) as? ProbeOutcome.Playable)?.info ?: return null
  return if (copy.isWholeCopyOf(length)) HeldCopy(file, copy.displaySize, length) else null
}
