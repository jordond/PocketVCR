package com.pocketvcr.feature.player.ui.components

import androidx.compose.runtime.Immutable
import com.pocketvcr.ui.hardware.television.TelevisionStance

/**
 * Holds the television's [stance], chosen from the room the layout has. It is not [known] until that room is measured,
 * and the Model is not told a stance that is not. Where [tips] is false the set takes the stance at once, so it tips
 * over only for a change the user sees happen.
 */
@Immutable
internal data class MeasuredStance(
  val stance: TelevisionStance,
  val known: Boolean = true,
  val tips: Boolean = true,
) {
  companion object {
    val Wide = MeasuredStance(TelevisionStance.Wide)
  }
}
