package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.Tape

/**
 * Gives a tape whose frame is provisional the shape of its first video before the deck, a preview or a copy uses the
 * frame. Without it the first use of a tape made before its video could be read would be in [DefaultTapeFrame].
 */
internal interface SettleFrame {
  /**
   * Gives [tape] as stored once its first video's size is: the size it has, what the platform says of a video not on
   * the device, or what the video reads as. Gives [tape] itself when its frame is not provisional, or when the size
   * cannot be told yet, which leaves it provisional.
   */
  suspend operator fun invoke(tape: Tape): Tape
}
