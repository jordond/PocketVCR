package com.pocketvcr.feature.library.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.domain.analytics.StoreDoor
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.ShelfView
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.ui.components.SleeveOrigin

@Immutable
internal sealed interface ShelfAction {
  data object AddVideo : ShelfAction

  data object OpenSettings : ShelfAction

  /** The store, by one of the shelf's doors into it. */
  data class OpenStore(
    val door: StoreDoor,
  ) : ShelfAction

  /** The flyer over the tapes was tapped, which opens what it is about. */
  data object OpenFlyer : ShelfAction

  /** The flyer's close button: it is put away for good. */
  data object DismissFlyer : ShelfAction

  /**
   * [origin] is the tape's sleeve or spine as it was on the screen when it was tapped,
   * and null for a card of the grid, which has no tape to pull out.
   */
  data class Play(
    val id: TapeId,
    val origin: SleeveOrigin? = null,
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

  /** The list of what is on the tape. */
  data class OpenContents(
    val id: TapeId,
  ) : ShelfAction

  data class AddVideos(
    val id: TapeId,
  ) : ShelfAction

  /** Trim the one video of a tape of one. */
  data class Trim(
    val id: TapeId,
  ) : ShelfAction

  data class Remove(
    val id: TapeId,
  ) : ShelfAction

  data class Export(
    val id: TapeId,
  ) : ShelfAction

  data class Edit(
    val id: TapeId,
  ) : ShelfAction

  data class SetOrder(
    val order: ShelfOrder,
  ) : ShelfAction

  /**
   * A spine of the Shelf view was tapped, which takes its tape off the case into the hand.
   * [spine] is where it stands, as laid out, and [tilt] the degrees it leans by.
   */
  data class Pull(
    val id: TapeId,
    val spine: Rect,
    val tilt: Float = 0f,
  ) : ShelfAction

  /** The tape in hand goes back on the case. */
  data object PutBack : ShelfAction

  data class SetView(
    val view: ShelfView,
  ) : ShelfAction

  /** The user chose to keep a tape whose video is missing. */
  data object KeepMissing : ShelfAction

  /** The user chose to change which photos the app may see. */
  data object ChoosePhotos : ShelfAction

  data object Retry : ShelfAction
}
