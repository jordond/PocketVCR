package com.pocketvcr.core.domain.tape

/** Puts a video on the shelf as a tape of one. */
interface AddTape {
  /** With [TapeReuse.Never] the outcome is always a new tape, never [AddTapeOutcome.Existing]. */
  suspend operator fun invoke(
    video: VideoRef,
    reuse: TapeReuse = TapeReuse.Reuse,
  ): AddTapeOutcome
}

/** Whether a tape already on the shelf for a video stands in for a new one. */
enum class TapeReuse {
  /** The tape the video is the only one on is the result. */
  Reuse,

  /** A new tape is made, as a video can be on any number of tapes. */
  Never,
}

sealed interface AddTapeOutcome {
  /** A tape that was made for the video. */
  data class Added(
    val tape: Tape,
  ) : AddTapeOutcome

  /** The tape the video is the only one on, already on the shelf. */
  data class Existing(
    val tape: Tape,
  ) : AddTapeOutcome

  /** The video could not be read, so nothing was stored. */
  data object Unreadable : AddTapeOutcome

  /** A guest's shelf has no room for another video, so nothing was stored. */
  data object ShelfFull : AddTapeOutcome
}

/** Puts videos on a tape that is already on the shelf. */
interface AddParts {
  /**
   * Adds [videos] in the order given, after the ones on [tape]. A video the tape holds already is
   * left out, and one that goes over a limit is reported and not added.
   */
  suspend operator fun invoke(
    tape: Tape,
    videos: List<VideoRef>,
  ): AddPartsOutcome
}

sealed interface AddPartsOutcome {
  /** The videos that were put on the tape: every one that fitted and could be read. */
  val added: List<TapePart>

  /** The tape is not on the shelf any more, so nothing was added. */
  data object TapeGone : AddPartsOutcome {
    override val added: List<TapePart> = emptyList()
  }

  /** Every video was put on the tape, or was on it already. */
  data class Added(
    override val added: List<TapePart>,
  ) : AddPartsOutcome

  /** Some videos could not be read, so those were not stored. */
  data class Unreadable(
    override val added: List<TapePart>,
    val which: List<VideoRef>,
  ) : AddPartsOutcome

  /** The tape holds [TapeLimits.MostVideos], so the videos in [left] were not added. */
  data class TapeFull(
    override val added: List<TapePart>,
    val left: List<VideoRef>,
    val unreadable: List<VideoRef> = emptyList(),
  ) : AddPartsOutcome

  /**
   * A guest's shelf has no room for the videos in [left]. The videos the tape's own limit
   * stopped are in [tapeFull], so each video is named once, under the reason that stopped it.
   */
  data class ShelfFull(
    override val added: List<TapePart>,
    val left: List<VideoRef>,
    val unreadable: List<VideoRef> = emptyList(),
    val tapeFull: List<VideoRef> = emptyList(),
  ) : AddPartsOutcome
}
