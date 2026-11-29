package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.domain.library.LibraryWatch
import com.pocketvcr.core.domain.tape.add.ShelveVideo
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.MediaAccessAnswer
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Event
import dev.zacsweers.metro.Inject

/**
 * Holds none of the Model's state: each step gives what the Model is to do next. The tape that
 * waits to be taped on is [ShelfIncoming]'s, since it is set with the tapes it is among.
 */
@Inject
internal class ShelfAdds(
  private val shelveVideo: ShelveVideo,
  private val library: LibraryWatch,
  private val analytics: Analytics,
) {
  /**
   * Is true while a picked video is being made into a tape, so a tape that appears now is that one.
   */
  var expecting = false
    private set

  private var requesting = false

  private var accessCounted: LibraryAccess? = null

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
   * Refuses while an earlier ask is unanswered, and on a guest's [full] shelf, so the guest is told
   * before picking a video and not after.
   */
  fun begin(full: Boolean): AddStart {
    if (requesting) return AddStart.Waiting
    if (full) return AddStart.ShelfFull
    requesting = true
    return AddStart.Ask
  }

  /**
   * Counts the access answer when it is first known and when it changes.
   */
  fun open(pickerRoom: Int): Event {
    requesting = false
    val access = library.access()
    count(access)
    return when (access) {
      LibraryAccess.Full, LibraryAccess.Limited -> Event.OpenGrid
      LibraryAccess.PickerOnly, LibraryAccess.None -> Event.OpenPicker(pickerRoom)
    }
  }

  // Where the system picker is the way in nothing was asked, so nothing is counted.
  private fun count(access: LibraryAccess) {
    if (access == accessCounted) return
    accessCounted = access
    val answer =
      when (access) {
        LibraryAccess.Full -> MediaAccessAnswer.Full
        LibraryAccess.Limited -> MediaAccessAnswer.Limited
        LibraryAccess.None -> MediaAccessAnswer.Denied
        LibraryAccess.PickerOnly -> return
      }
    analytics.track(AnalyticsEvent.MediaAccessAnswered(answer))
  }

  internal sealed interface AddEnd {
    data class Made(
      val tape: TapeId,
    ) : AddEnd

    data class Said(
      val event: Event,
    ) : AddEnd
  }

  internal enum class AddStart { Ask, Waiting, ShelfFull }
}
