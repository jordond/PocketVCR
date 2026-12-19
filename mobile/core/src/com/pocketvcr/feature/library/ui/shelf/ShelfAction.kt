package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.ui.sleeve.SleeveOrigin

@Immutable
internal sealed interface ShelfAction {
  data object AddVideo : ShelfAction

  data object OpenSettings : ShelfAction

  data class OpenStore(
    val door: StoreDoor,
  ) : ShelfAction

  data object OpenFlyer : ShelfAction

  data object DismissFlyer : ShelfAction

  /**
   * Carries the tapped sleeve or spine as [origin], null for a card of the grid, which has no tape to
   * pull out.
   */
  data class Play(
    val id: TapeId,
    val origin: SleeveOrigin? = null,
  ) : ShelfAction

  data class Arrived(
    val id: TapeId,
    val origin: SleeveOrigin,
    val begins: Boolean = false,
  ) : ShelfAction

  data class OpenActions(
    val id: TapeId,
  ) : ShelfAction

  data object CloseActions : ShelfAction

  data class OpenContents(
    val id: TapeId,
  ) : ShelfAction

  data class AddVideos(
    val id: TapeId,
  ) : ShelfAction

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

  data class Pull(
    val id: TapeId,
    val spine: Rect,
    val tiltDegrees: Float = 0f,
  ) : ShelfAction

  data object PutBack : ShelfAction

  data class SetView(
    val view: ShelfView,
  ) : ShelfAction

  data object KeepMissing : ShelfAction

  data object ChoosePhotos : ShelfAction

  data object FindVideo : ShelfAction

  data object Retry : ShelfAction
}
