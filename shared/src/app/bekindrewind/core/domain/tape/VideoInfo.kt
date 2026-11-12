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
)
