package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.video.VideoRef

@Immutable
internal data class OverLimit(
  val bound: PickBound,
  val limit: Int,
  val fit: Int,
  val leftOff: List<VideoRef>,
  val proceed: OverLimitProceed,
  // The dialog is the add's whose card is up, so the card goes when it shows. Another add's card stays.
  val endsTaping: Boolean = false,
)
