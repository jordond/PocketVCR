package com.pocketvcr.feature.deck.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.ui.components.TransportButton

@Immutable
internal sealed interface PlayerAction {
  data class Press(
    val button: TransportButton,
  ) : PlayerAction

  /** The remote's index keys, which wind to the start of the next video or of this one or the one before. */
  data class Index(
    val forward: Boolean,
  ) : PlayerAction

  data class Hold(
    val button: TransportButton,
    val held: Boolean,
  ) : PlayerAction

  data class Fullscreen(
    val on: Boolean,
  ) : PlayerAction

  /** A tap on the picture in fullscreen, which brings the controls back. */
  data object Touch : PlayerAction

  /** The DISPLAY key, which keeps the on-screen display up or lets it hide. */
  data object Display : PlayerAction

  /** The ZOOM key, on the picture, on the remote and on a keyboard: the picture fills the tube or is fitted in it again. */
  data object Zoom : PlayerAction

  /** The television has come to rest standing [tall] or lying wide. */
  data class Stand(
    val tall: Boolean,
  ) : PlayerAction

  /** A tap on the television, which brings the on-screen display up for a moment. */
  data object FlashDisplay : PlayerAction

  /** The television does not draw the logo at the head of the tape, so the tape plays now. */
  data object SkipIdent : PlayerAction

  data class PictureControls(
    val open: Boolean,
  ) : PlayerAction

  /** The remote button beside export, and the button that puts the remote away. */
  data class Remote(
    val open: Boolean,
  ) : PlayerAction

  data class SetWear(
    val wear: Float,
  ) : PlayerAction

  data class SetTapeSpeed(
    val speed: TapeSpeed,
  ) : PlayerAction

  /** The date stamp key of a remote that has one. */
  data class SetDateStamp(
    val on: Boolean,
  ) : PlayerAction

  data class SetTracking(
    val tracking: Float,
  ) : PlayerAction

  data class SetShape(
    val shape: PictureShape,
  ) : PlayerAction

  /** A finger moved the cropped picture by [by] of its length along the way it slides. */
  data class SlidePicture(
    val by: Float,
  ) : PlayerAction

  data object SlideEnded : PlayerAction

  data class SetFormat(
    val format: TapeFormat,
  ) : PlayerAction

  data class SetTvGlass(
    val on: Boolean,
  ) : PlayerAction

  data object ResetLook : PlayerAction

  data object Rename : PlayerAction

  data object Export : PlayerAction

  /** The tag that shows an export running, which may be of another tape. */
  data object ExportProgress : PlayerAction

  data object Eject : PlayerAction

  /** The deck display's tab, and fullscreen's list key, which open the list of what is on the tape. */
  data class OpenList(
    val open: Boolean,
  ) : PlayerAction

  /** A tap on a video of the list, which winds the deck to it. */
  data class ChoosePart(
    val part: PartId,
  ) : PlayerAction

  /** "Trim" on a video of the list. */
  data class TrimPart(
    val part: PartId,
  ) : PlayerAction

  data object Retry : PlayerAction

  /** Cancel on the wait for a download or the 1080p copy. */
  data object CancelWait : PlayerAction

  /** A tap on the takeover, which hides the rest of the insert. */
  data object SkipTakeover : PlayerAction

  /** The television's tube came on or went off, where the set has a tube to hear. */
  data class TubeSwitched(
    val on: Boolean,
  ) : PlayerAction
}
