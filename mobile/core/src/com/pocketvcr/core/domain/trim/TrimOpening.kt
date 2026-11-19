package com.pocketvcr.core.domain.trim

import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import kotlin.time.Duration

/** Where a video stands among the videos that play, as the deck and the list number them. */
data class PartNumbering(
  val number: Int,
  val of: Int,
  val mark: Duration,
)

/** Something learned on the way to opening, which the screen shows before it is done. */
sealed interface TrimStep {
  data class Numbered(
    val numbering: PartNumbering,
  ) : TrimStep

  data class Shaped(
    val aspect: Float,
  ) : TrimStep

  /** The copy is being made, as [progress] says: waiting, downloading, copying or held. */
  data class Preparing(
    val progress: PrepareProgress,
  ) : TrimStep
}

/** Why a video cannot be trimmed. */
sealed interface TrimStop {
  data object NotReady : TrimStop

  data object Gone : TrimStop

  /** The video is under the shortest part, so the whole of it plays. */
  data class TooShort(
    val seconds: Int,
  ) : TrimStop

  data class Failed(
    val error: MediaError,
  ) : TrimStop
}

sealed interface TrimOpened {
  /** The video is not on the tape any more. */
  data object NotOnTape : TrimOpened

  data class Stopped(
    val stop: TrimStop,
  ) : TrimOpened

  /**
   * Ready to be moved about in: [stored] as the tape has it, [fitted] to the video as it is now,
   * [length] on the frame grid, and the [copy] the player holds.
   */
  data class Loaded(
    val tape: TapeId,
    val stored: TapePart,
    val fitted: TapePart,
    val length: Duration,
    val copy: VideoRef,
  ) : TrimOpened
}

/**
 * Everything that has to be true before a video can be trimmed: it is on the tape, ready, not gone,
 * long enough, and has a copy that plays, which is made first when there is none.
 */
interface TrimOpening {
  suspend fun open(
    tape: TapeId,
    part: PartId,
    report: (TrimStep) -> Unit,
  ): TrimOpened
}
