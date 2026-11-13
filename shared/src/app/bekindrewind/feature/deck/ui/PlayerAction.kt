package app.bekindrewind.feature.deck.ui

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.TapeSound
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.ui.components.TransportButton

@Immutable
internal sealed interface PlayerAction {
  data class Press(
    val button: TransportButton,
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

  /** A tap on the television, which brings the on-screen display up for a moment. */
  data object FlashDisplay : PlayerAction

  data class PictureControls(
    val open: Boolean,
  ) : PlayerAction

  data class SetWear(
    val wear: Float,
  ) : PlayerAction

  data class SetTapeSpeed(
    val speed: TapeSpeed,
  ) : PlayerAction

  data class SetTracking(
    val tracking: Float,
  ) : PlayerAction

  data class SetSound(
    val sound: TapeSound,
  ) : PlayerAction

  data class SetShape(
    val shape: PictureShape,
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

  data object Retry : PlayerAction

  /** Cancel on the wait for a download or the 1080p copy. */
  data object CancelWait : PlayerAction

  /** A tap on the takeover, which hides the rest of the insert. */
  data object SkipTakeover : PlayerAction
}
