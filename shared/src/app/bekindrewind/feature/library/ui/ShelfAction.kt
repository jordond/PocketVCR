package app.bekindrewind.feature.library.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import app.bekindrewind.core.domain.tape.ShelfOrder
import app.bekindrewind.core.domain.tape.TapeId

@Immutable
internal sealed interface ShelfAction {
  data object AddVideo : ShelfAction

  data object OpenSettings : ShelfAction

  data object OpenGallery : ShelfAction

  /** [origin] is where the tape's sleeve is on the screen, when it was tapped. */
  data class Play(
    val id: TapeId,
    val origin: Rect? = null,
  ) : ShelfAction

  data class OpenActions(
    val id: TapeId,
  ) : ShelfAction

  data object CloseActions : ShelfAction

  data class Remove(
    val id: TapeId,
  ) : ShelfAction

  data class Export(
    val id: TapeId,
  ) : ShelfAction

  data class Rename(
    val id: TapeId,
  ) : ShelfAction

  data class SetOrder(
    val order: ShelfOrder,
  ) : ShelfAction

  /** The user chose to keep a tape whose video is missing. */
  data object KeepMissing : ShelfAction

  /** The user chose to change which photos the app may see. */
  data object ChoosePhotos : ShelfAction

  data object Retry : ShelfAction
}
