package app.bekindrewind.core.domain.tape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import kotlin.time.Duration

@Immutable
data class VideoInfo(
  val duration: Duration,
  /** The picture as it is shown, with rotation and pixel shape already applied. */
  val displaySize: IntSize,
  val frameRate: Float?,
) {
  private val shortSidePx: Int
    get() = minOf(displaySize.width, displaySize.height)

  /** Whether the deck plays a smaller copy of the video and not the video itself. */
  val needsCopy: Boolean
    get() = shortSidePx > CopyShortSidePx

  /** The height of that copy, which keeps the picture's shape: 1080 for a wide video, more for a tall one. */
  val copyHeightPx: Int
    get() = (CopyShortSidePx.toLong() * displaySize.height / shortSidePx).toInt()
}

/** The short side of the copy the deck plays in place of a larger video. */
const val CopyShortSidePx = 1080
