package com.pocketvcr.feature.library.ui.shelf

import co.touchlab.kermit.Logger
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.shelf.ShelfAdds.AddEnd
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Event
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Incoming
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Log = Logger.withTag("ShelfIncoming")

internal class ShelfIncoming(
  private val scope: CoroutineScope,
  private val adding: ShelfAdds,
  private val labelPictures: LabelPictureCache,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
  private val emit: (Event) -> Unit,
) {
  fun add(video: VideoRef) {
    val failed = {
      updateState { it.copy(incoming = null) }
      emit(Event.Unreadable)
    }
    scope.launchReporting(Log, "Could not put a video on the shelf", onFailure = failed) {
      when (val end = adding.add(video)) {
        is AddEnd.Made -> {
          shelve(end.tape)
        }
        is AddEnd.Said -> {
          updateState { it.copy(incoming = null) }
          emit(end.event)
        }
      }
    }
  }

  /**
   * Starts the taping of [id] once its picture is ready or cannot be made. Its sleeve is not shown
   * until then.
   */
  fun shelve(id: TapeId) {
    if (state.value.incoming?.let { it.tape == id && it.ready } == true) return
    updateState { it.copy(incoming = Incoming(id)) }
    scope.launch {
      val tape = state.first { shelf -> shelf.tapes.any { it.id == id } }.tapes.first { it.id == id }
      labelPictures.await(tape)
      // Taken with the word to tape, so the sleeve is not taped on before its picture is in the state.
      val pictures = labelPictures.pictures.value
      updateState {
        if (it.incoming?.tape == id) it.copy(incoming = Incoming(id, ready = true), pictures = pictures) else it
      }
    }
  }

  fun shelved() {
    updateState { it.copy(incoming = null) }
  }
}
