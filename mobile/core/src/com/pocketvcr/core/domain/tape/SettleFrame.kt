package com.pocketvcr.core.domain.tape

/**
 * Gives a tape whose frame is provisional the shape of its first video before the frame is
 * used: by the deck, a preview or a copy of the tape. Without it the first use of a tape that was
 * made before its video could be read would be in [DefaultTapeFrame].
 */
interface SettleFrame {
  /**
   * [tape] as it is stored once its first video's size is: the size it has, or what the platform
   * says of a video that is not on the device, or what the video reads as. [tape] itself when its
   * frame is not provisional, or when the size cannot be told yet, which leaves it provisional.
   */
  suspend operator fun invoke(tape: Tape): Tape
}
