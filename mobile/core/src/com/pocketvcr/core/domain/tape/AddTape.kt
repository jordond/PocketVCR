package com.pocketvcr.core.domain.tape

/** Puts a video on the shelf as a tape. */
interface AddTape {
  suspend operator fun invoke(video: VideoRef): AddTapeOutcome
}

sealed interface AddTapeOutcome {
  /** A tape that was made for the video. */
  data class Added(
    val tape: Tape,
  ) : AddTapeOutcome

  /** The tape already on the shelf for the video. */
  data class Existing(
    val tape: Tape,
  ) : AddTapeOutcome

  /** The video could not be read, so nothing was stored. */
  data object Unreadable : AddTapeOutcome

  /** A guest's shelf has no room for another tape, so nothing was stored. */
  data object ShelfFull : AddTapeOutcome
}
