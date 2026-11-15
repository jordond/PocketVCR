package com.pocketvcr.feature.library.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.navigation.PlayerEntry

@Immutable
internal sealed interface ShelfAction {
  data object AddVideo : ShelfAction

  data object OpenSettings : ShelfAction

  data object OpenGallery : ShelfAction

  data object OpenStore : ShelfAction

  /**
   * [origin] is the tape's sleeve as it was on the screen when it was tapped, or when a new tape
   * landed on it, which is played as [PlayerEntry.NewTape].
   */
  data class Play(
    val id: TapeId,
    val origin: SleeveOrigin? = null,
    val entry: PlayerEntry = PlayerEntry.FromShelf,
  ) : ShelfAction

  /** The sleeve of a tape that is on its way to the shelf has been laid out at [origin]. */
  data class Arrived(
    val id: TapeId,
    val origin: SleeveOrigin,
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
