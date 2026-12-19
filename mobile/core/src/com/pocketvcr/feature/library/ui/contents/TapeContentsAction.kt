package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.ui.trim.TrimTab
import kotlin.time.Duration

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

  /**
   * Asks for the picture of [part] at [into] its kept length, as the tape slides under the head.
   */
  data class Look(
    val part: PartId,
    val into: Duration,
  ) : TapeContentsAction

  /**
   * Turns [part]'s block into a trim lane.
   */
  data class Trim(
    val part: PartId,
  ) : TapeContentsAction

  /**
   * Moves the [tab] end of the trim to [at] in the video. The end's [at] is the first moment cut.
   */
  data class TrimMove(
    val tab: TrimTab,
    val at: Duration,
  ) : TapeContentsAction

  /**
   * Puts the trim's ends back where they were when the lane opened.
   */
  data object TrimUndo : TapeContentsAction

  data object TrimDone : TapeContentsAction

  /**
   * Keeps the trim and opens the trim screen on the same video.
   */
  data object TrimFine : TapeContentsAction

  /**
   * Leaves the lane and keeps nothing.
   */
  data object TrimLeave : TapeContentsAction

  /**
   * Turns the picture of [part] a quarter turn clockwise, as it is seen.
   */
  data class Turn(
    val part: PartId,
  ) : TapeContentsAction

  /**
   * Mirrors the picture of [part] left to right, as it is seen.
   */
  data class Flip(
    val part: PartId,
  ) : TapeContentsAction

  /**
   * Keeps how close the picture of [part] is cut and where from, once a finger lifts.
   */
  data class Zoom(
    val part: PartId,
    val cut: PictureCut,
  ) : TapeContentsAction

  /**
   * Puts the picture of [part] back as its video has it: not turned, not mirrored and all of it.
   */
  data class ResetPicture(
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

  /**
   * Opens the system picker for a video to put in place of [part]'s missing one.
   */
  data class FindVideo(
    val part: PartId,
  ) : TapeContentsAction
}
