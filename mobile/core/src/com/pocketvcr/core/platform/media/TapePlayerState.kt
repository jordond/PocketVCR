package com.pocketvcr.core.platform.media

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError
import kotlin.time.Duration

internal enum class TapePlayerPhase {
  Empty,
  Loading,
  Ready,
  Ended,
  Failed,
}

@Immutable
internal data class TapePlayerState(
  val phase: TapePlayerPhase = TapePlayerPhase.Empty,
  val playing: Boolean = false,
  val duration: Duration? = null,
  val shuttleRate: Float? = null,
  val error: MediaError? = null,
)
