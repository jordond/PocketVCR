package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.ui.hardware.deck.TransportButton

@Immutable
internal sealed interface PlayerAction {
  data class Press(
    val button: TransportButton,
  ) : PlayerAction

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

  data object Touch : PlayerAction

  data object Display : PlayerAction

  data object Zoom : PlayerAction

  data class Stand(
    val tall: Boolean,
  ) : PlayerAction

  data object FlashDisplay : PlayerAction

  data object SkipIdent : PlayerAction

  data class PictureControls(
    val open: Boolean,
  ) : PlayerAction

  data class Remote(
    val open: Boolean,
  ) : PlayerAction

  data class SetWear(
    val wear: Float,
  ) : PlayerAction

  data class SetTapeSpeed(
    val speed: TapeSpeed,
  ) : PlayerAction

  data class SetDateStamp(
    val on: Boolean,
  ) : PlayerAction

  data class SetTracking(
    val tracking: Float,
  ) : PlayerAction

  data class SetShape(
    val shape: PictureShape,
  ) : PlayerAction

  data class SlidePicture(
    /**
     * Fraction of the picture's length along its slide axis.
     */
    val by: Float,
  ) : PlayerAction

  data object SlideEnded : PlayerAction

  data class SetFormat(
    val format: TapeFormat,
  ) : PlayerAction

  data class SetDeck(
    val deck: DeckStyle,
  ) : PlayerAction

  data class SetTvGlass(
    val on: Boolean,
  ) : PlayerAction

  data class SetTapeHiss(
    val on: Boolean,
  ) : PlayerAction

  data object ResetLook : PlayerAction

  data object Rename : PlayerAction

  data object Export : PlayerAction

  data object ExportProgress : PlayerAction

  data object Eject : PlayerAction

  data class OpenList(
    val open: Boolean,
  ) : PlayerAction

  data class ChoosePart(
    val part: PartId,
  ) : PlayerAction

  data class TrimPart(
    val part: PartId,
  ) : PlayerAction

  data object Retry : PlayerAction

  data object CancelWait : PlayerAction

  data object SkipTakeover : PlayerAction

  data class TubeSwitched(
    val on: Boolean,
  ) : PlayerAction
}
