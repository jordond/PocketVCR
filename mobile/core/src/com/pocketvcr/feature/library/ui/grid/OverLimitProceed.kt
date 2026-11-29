package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef

@Immutable
internal sealed interface OverLimitProceed {
  data object Nothing : OverLimitProceed

  data class Add(
    val videos: List<VideoRef>,
  ) : OverLimitProceed

  /**
   * Says the videos that fitted failed to be made ready, so the tape is gone.
   */
  data object Lost : OverLimitProceed

  /**
   * Shelves [tape], which has the videos already. When the copies were [stopped] meanwhile, a new
   * tape is shelved as it is and not played.
   */
  data class Shelve(
    val tape: TapeId,
    val stopped: Boolean = false,
  ) : OverLimitProceed
}
