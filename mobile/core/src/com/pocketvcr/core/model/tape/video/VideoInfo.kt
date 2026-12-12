package com.pocketvcr.core.model.tape.video

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.media.VideoFormat
import kotlin.time.Duration

@Immutable
internal data class VideoInfo(
  val duration: Duration,
  // With rotation and pixel shape already applied.
  val displaySize: IntSize,
  val frameRate: Float?,
  // Null when the prober did not say: a report needs it, the deck does not.
  val format: VideoFormat? = null,
) {
  private val shortSidePx: Int
    get() = minOf(displaySize.width, displaySize.height)

  /**
   * Holds when the deck plays a smaller copy in place of the video.
   */
  val needsCopy: Boolean
    get() = shortSidePx > CopyShortSidePx

  /**
   * Keeps the picture's shape: 1080 for a wide video, more for a tall one.
   */
  val copyHeightPx: Int
    get() = (CopyShortSidePx.toLong() * displaySize.height / shortSidePx).toInt()
}

internal const val CopyShortSidePx = 1080
