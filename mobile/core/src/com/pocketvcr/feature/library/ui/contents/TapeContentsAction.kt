package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.PartId

@Immutable
internal sealed interface TapeContentsAction {
  data object Back : TapeContentsAction

  /**
   * Moves [part] to place [to], counted from 0 over every video of the tape. Earlier and Later are a move of one.
   */
  data class Move(
    val part: PartId,
    val to: Int,
  ) : TapeContentsAction

  /**
   * Opens the player at [part].
   */
  data class Play(
    val part: PartId,
  ) : TapeContentsAction

  data class Trim(
    val part: PartId,
  ) : TapeContentsAction

  data class TakeOff(
    val part: PartId,
  ) : TapeContentsAction

  data class Dismiss(
    val part: PartId,
  ) : TapeContentsAction

  data class Retry(
    val part: PartId,
  ) : TapeContentsAction

  data object AddVideos : TapeContentsAction

  data object ChoosePhotos : TapeContentsAction
}
