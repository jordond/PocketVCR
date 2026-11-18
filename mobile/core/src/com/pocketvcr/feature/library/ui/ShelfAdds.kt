package com.pocketvcr.feature.library.ui

import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.ShelveVideo
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.VideoLibrary
import com.pocketvcr.feature.library.ui.ShelfModel.Event
import com.pocketvcr.feature.library.ui.ShelfModel.Incoming
import com.pocketvcr.feature.library.ui.ShelfModel.State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The way a new tape comes onto the shelf, for the shelf's Model: "Add a video", what the picker
 * brought, and the tape that waits to be taped on. [pictured] returns once a tape's picture
 * is read or cannot be.
 */
internal class ShelfAdds(
  private val shelveVideo: ShelveVideo,
  private val library: VideoLibrary,
  private val scope: CoroutineScope,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
  private val emit: (Event) -> Unit,
  private val pictured: suspend (Tape) -> Unit,
) {
  /** A picked video is being made into a tape, so a tape that appears now is that one. */
  var expecting = false
    private set

  private var requesting = false

  /**
   * What the system picker brought when the library cannot be listed. One video is put on the shelf
   * as it always was, and several go to the grid, which tapes them onto one tape in the order
   * the system hands them back.
   */
  fun picked(videos: List<VideoRef>) {
    when (videos.size) {
      0 -> Unit
      1 -> add(videos.single())
      else -> emit(Event.TapeSeveral(videos))
    }
  }

  /**
   * Puts [video] on the shelf, where the screen tapes it and leaves it while it is made ready (D151,
   * D216, D219). A video that is already a tape plays at once, and one that cannot be read is not
   * kept.
   */
  fun add(video: VideoRef) {
    scope.launch {
      expecting = true
      val outcome =
        try {
          shelveVideo(video)
        } finally {
          expecting = false
        }
      when (outcome) {
        is AddTapeOutcome.Added -> {
          shelve(outcome.tape.id)
        }
        is AddTapeOutcome.Existing -> {
          updateState { it.copy(incoming = null) }
          emit(Event.Play(outcome.tape.id))
        }
        AddTapeOutcome.Unreadable -> {
          updateState { it.copy(incoming = null) }
          emit(Event.Unreadable)
        }
        AddTapeOutcome.ShelfFull -> {
          updateState { it.copy(incoming = null) }
          emit(Event.OpenGate(Gate.Shelf))
        }
      }
    }
  }

  /**
   * A tape that was just made is to be taped onto the shelf. Its sleeve is not shown until then,
   * and the taping starts once its picture is ready or cannot be made.
   */
  fun shelve(id: TapeId) {
    if (state.value.incoming?.let { it.tape == id && it.ready } == true) return
    updateState { it.copy(incoming = Incoming(id)) }
    scope.launch {
      val tape = state.first { shelf -> shelf.tapes.any { it.id == id } }.tapes.first { it.id == id }
      pictured(tape)
      updateState { if (it.incoming?.tape == id) it.copy(incoming = Incoming(id, ready = true)) else it }
    }
  }

  /** The taping of the incoming tape has begun, which shows and hides its sleeve from here. */
  fun shelved() {
    updateState { it.copy(incoming = null) }
  }

  /**
   * Whether "Add a video" may ask for access now. It may not while an earlier ask has not been
   * answered, or on a guest's full shelf, where the guest is told before picking a video and not
   * after.
   */
  fun begin(): Boolean {
    if (requesting) return false
    if (state.value.full) {
      emit(Event.OpenGate(Gate.Shelf))
      return false
    }
    requesting = true
    return true
  }

  /** Access was answered: the grid where the library can be listed, otherwise the picker. */
  fun open() {
    requesting = false
    when (library.access()) {
      LibraryAccess.Full, LibraryAccess.Limited -> emit(Event.OpenGrid)
      LibraryAccess.PickerOnly, LibraryAccess.None -> emit(Event.OpenPicker(state.value.pickerRoom))
    }
  }
}

/** The parts of each tape whose video is among [videos], by tape. A tape with none has no entry. */
internal fun List<Tape>.partsOf(videos: Set<VideoRef>): Map<TapeId, Set<PartId>> =
  associate { tape -> tape.id to tape.parts.filter { it.video in videos }.mapTo(mutableSetOf()) { it.id } }
    .filterValues { it.isNotEmpty() }
