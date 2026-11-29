package com.pocketvcr.core.platform.media

import androidx.compose.runtime.Immutable
import kotlin.time.Duration

/**
 * In the video's own time. [to] is exclusive.
 */
@Immutable
internal data class ClipSpan(
  val from: Duration,
  val to: Duration,
)

/**
 * In the video's own time. Whoever takes it closes it.
 */
internal class ClipFrame(
  val at: Duration,
  val thumbnail: VideoThumbnail,
) : AutoCloseable {
  override fun close() = thumbnail.close()
}
