package com.pocketvcr.core.domain.export

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

/** What an export draws on the picture. Exports are clean by default. */
@Immutable
sealed interface OnScreenText {
  data object Off : OnScreenText

  /** PLAY and the tape counter, as the deck shows them. Drawn clean, after the VHS effect. */
  data object PlayAndCounter : OnScreenText

  /**
   * A camcorder date stamp on each video, part of the recording, so the VHS effect degrades it
   *. A video shows its own date where the composition knows it, and otherwise [undated]: the
   * day the tape was added, which is all a caller with one whole video has to give. The clock then
   * runs on from there through the video.
   */
  data class DateStamp(
    val undated: Instant,
  ) : OnScreenText
}
