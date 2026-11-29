package com.pocketvcr.core.model.trim

import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration

internal sealed interface TrimOpeningOutcome {
  data object NotOnTape : TrimOpeningOutcome

  data class Stopped(
    val stop: TrimStop,
  ) : TrimOpeningOutcome

  /**
   * Gives [stored] as the tape has it, [fitted] to the video as it is now, [length] on the frame grid, and
   * the [copy] the player holds.
   */
  data class Loaded(
    val tape: TapeId,
    val stored: TapePart,
    val fitted: TapePart,
    val length: Duration,
    val copy: VideoRef,
  ) : TrimOpeningOutcome
}
