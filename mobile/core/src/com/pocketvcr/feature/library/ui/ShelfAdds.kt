package com.pocketvcr.feature.library.ui

import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.library.LibraryWatch
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.ShelveVideo
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.feature.library.ui.ShelfModel.Event

/**
 * The way a new tape comes onto the shelf, for the shelf's Model: "Add a video" and the video it
 * brings. It holds no state of the Model's: each step gives what the Model is to do next, and the
 * tape that waits to be taped on is the Model's, since it is set with the tapes it is among.
 */
internal class ShelfAdds(
  private val shelveVideo: ShelveVideo,
  private val library: LibraryWatch,
) {
  /** A picked video is being made into a tape, so a tape that appears now is that one. */
  var expecting = false
    private set

  private var requesting = false

  /**
   * Puts [video] on the shelf, where the screen tapes it and leaves it while it is made ready (D151,
   * D216, D219). A video that is already a tape plays at once, and one that cannot be read is not
   * kept.
   */
  suspend fun add(video: VideoRef): AddEnd {
    expecting = true
    val outcome =
      try {
        shelveVideo(video)
      } finally {
        expecting = false
      }
    return when (outcome) {
      is AddTapeOutcome.Added -> AddEnd.Made(outcome.tape.id)
      is AddTapeOutcome.Existing -> AddEnd.Said(Event.Play(outcome.tape.id))
      AddTapeOutcome.Unreadable -> AddEnd.Said(Event.Unreadable)
      AddTapeOutcome.ShelfFull -> AddEnd.Said(Event.OpenGate(Gate.Shelf))
    }
  }

  /**
   * Whether "Add a video" may ask for access now. It may not while an earlier ask has not been
   * answered, or on a guest's [full] shelf, where the guest is told before picking a video and not
   * after.
   */
  fun begin(full: Boolean): AddStart {
    if (requesting) return AddStart.Waiting
    if (full) return AddStart.ShelfFull
    requesting = true
    return AddStart.Ask
  }

  /** Access was answered: the grid where the library can be listed, otherwise the picker, held to [pickerRoom]. */
  fun open(pickerRoom: Int): Event {
    requesting = false
    return when (library.access()) {
      LibraryAccess.Full, LibraryAccess.Limited -> Event.OpenGrid
      LibraryAccess.PickerOnly, LibraryAccess.None -> Event.OpenPicker(pickerRoom)
    }
  }

  internal sealed interface AddEnd {
    /** A tape was made, to be taped onto the shelf. */
    data class Made(
      val tape: TapeId,
    ) : AddEnd

    /** No tape is taped on, and [event] says why. */
    data class Said(
      val event: Event,
    ) : AddEnd
  }

  internal enum class AddStart { Ask, Waiting, ShelfFull }
}
