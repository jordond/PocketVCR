package com.pocketvcr.core.platform.media

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError
import kotlin.time.Duration

internal enum class TapeEdge {
  Start,
  End,
}

@Immutable
internal sealed interface TapePlayerEvent {
  data object FirstFrameShown : TapePlayerEvent

  data class SeekCompleted(
    val position: Duration,
  ) : TapePlayerEvent

  data class Ended(
    val position: Duration,
  ) : TapePlayerEvent

  /**
   * The picture holds at the end it ran into.
   */
  data class ShuttleReachedEdge(
    val edge: TapeEdge,
    val position: Duration,
  ) : TapePlayerEvent

  data class Failed(
    val error: MediaError,
  ) : TapePlayerEvent
}
