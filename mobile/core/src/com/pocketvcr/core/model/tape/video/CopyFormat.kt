package com.pocketvcr.core.model.tape.video

import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.TapeLimits
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Every copy is H.264 and AAC, SDR, the whole video and never a trim.
 *
 * filmstrip's `ExportSpec` pins the codecs, the height, [FrameRate], the SDR tone map and [KeyFrameInterval].
 * It cannot pin the audio: the app does not set the sample rate, and measured on both simulators a 44.1 kHz
 * mono source came out as 48 kHz stereo. The picture is not scaled up, so [ShortSidePx] is a limit. A slower
 * source is filled to [FrameRate] on every backend: filmstrip 0.5.0 writes every slot on Android too, so a
 * copy of a 24 fps video is a true 30.
 */
internal object CopyFormat {
  const val ShortSidePx = CopyShortSidePx

  const val FrameRate = TapeLimits.FramesPerSecond

  // Picture search lands on key frames, so closer ones give it more pictures to show.
  val KeyFrameInterval: Duration = 500.milliseconds

  // A copy further than this from its video's length counts as cut short.
  val LengthTolerance: Duration = FrameGrid.Frame * 3
}

/**
 * Takes this as the probe of a copy. A copy cut short is not trusted.
 */
internal fun VideoInfo.isWholeCopyOf(source: VideoInfo): Boolean = isWholeCopyOf(source.duration)

internal fun VideoInfo.isWholeCopyOf(length: Duration): Boolean =
  (duration - length).absoluteValue <= CopyFormat.LengthTolerance
