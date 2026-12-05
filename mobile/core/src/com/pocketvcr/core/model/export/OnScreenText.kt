package com.pocketvcr.core.model.export

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

@Immutable
internal sealed interface OnScreenText {
  data object Off : OnScreenText

  /**
   * PLAY and the tape counter, as the deck shows them. Drawn clean, after the VHS effect.
   */
  data object PlayAndCounter : OnScreenText

  /**
   * Stamps a camcorder date on each video as part of the recording, so the VHS effect degrades it. A video
   * shows its own date where the composition knows it, and otherwise [undated], the day the tape was added,
   * which is all a caller with one whole video has to give. The clock then runs on from there.
   */
  data class DateStamp(
    val undated: Instant,
  ) : OnScreenText

  /**
   * Stamps a member's own title at the top left and their own date and time at the bottom left, as part of the
   * recording. One clock runs from the first video's first frame through the whole copy.
   */
  data class Own(
    val text: OwnText,
  ) : OnScreenText
}
