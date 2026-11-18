package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.PartId

@Immutable
internal sealed interface TapeContentsAction {
  data object Back : TapeContentsAction

  /** [part] goes to place [to], counted from 0 over every video of the tape. Up and Down are a move of one. */
  data class Move(
    val part: PartId,
    val to: Int,
  ) : TapeContentsAction

  data class Trim(
    val part: PartId,
  ) : TapeContentsAction

  data class TakeOff(
    val part: PartId,
  ) : TapeContentsAction

  /** The user has seen that a video could not be added. */
  data class Dismiss(
    val part: PartId,
  ) : TapeContentsAction

  /** Makes the copy again of a video that is on the tape and whose copy could not be made. */
  data class Retry(
    val part: PartId,
  ) : TapeContentsAction

  data object AddVideos : TapeContentsAction

  /** The user chose to change which photos the app may see. */
  data object ChoosePhotos : TapeContentsAction
}
