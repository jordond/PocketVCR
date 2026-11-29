package com.pocketvcr.core.model.trim

import com.pocketvcr.core.model.media.MediaError
import kotlin.time.Duration

internal sealed interface TrimStop {
  data object NotReady : TrimStop

  data object Gone : TrimStop

  /**
   * A video under the shortest part plays whole.
   */
  data class TooShort(
    val length: Duration,
  ) : TrimStop

  data class Failed(
    val error: MediaError,
  ) : TrimStop
}
