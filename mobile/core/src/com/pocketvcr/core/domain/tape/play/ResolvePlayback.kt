package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.play.PlayWait
import com.pocketvcr.core.model.tape.play.PlaybackOutcome

/**
 * Finds what the deck plays for each video of a tape: its prepared copy for a tape of several and for a trimmed video,
 * and the video itself for a tape of one whole video unless that is over 1080p. A copy that is missing or does not play
 * is made again by the prepare queue, never trusted because the part says it is ready. Each video is read once.
 */
internal interface ResolvePlayback {
  /**
   * [wait] is told what is waited for, and null when nothing is.
   */
  suspend operator fun invoke(
    tape: Tape,
    wait: (PlayWait?) -> Unit,
  ): PlaybackOutcome
}
