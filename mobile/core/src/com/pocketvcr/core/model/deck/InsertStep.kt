package com.pocketvcr.core.model.deck

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.tape.play.PlayWait
import com.pocketvcr.core.model.tape.play.PlaybackOutcome

/**
 * Reports how far putting a tape in the deck has got, in the order it gets there.
 */
@Immutable
internal sealed interface InsertStep {
  data class Waiting(
    // Null when nothing is waited for.
    val wait: PlayWait?,
  ) : InsertStep

  data class Resolved(
    val playback: PlaybackOutcome.Ready,
  ) : InsertStep

  data class Framed(
    val frame: PictureRatio,
  ) : InsertStep
}
