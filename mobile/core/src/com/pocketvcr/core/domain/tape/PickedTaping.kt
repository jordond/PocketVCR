package com.pocketvcr.core.domain.tape

import androidx.compose.runtime.Immutable

/** How the taping of picked videos ended, which the grid answers with its state and one event. */
sealed interface TapingEnd {
  /** Every video that could be is on [tape], ready. */
  data class Taped(
    val tape: TapeId,
  ) : TapingEnd

  /** None of the videos could be played, so nothing is shelved. */
  data object AllFailed : TapingEnd

  data object Cancelled : TapingEnd

  /** A guest's shelf has no room. */
  data object ShelfFull : TapingEnd

  /** Some videos did not fit. They are named when the add is committed, while [added]'s copies go on. */
  data class LeftOff(
    val added: AddPickedOutcome.Started,
  ) : TapingEnd

  /** The system or the cover's Cancel stopped the copies, which leaves the videos on [tape], not ready. */
  data class Stopped(
    val tape: TapeId,
  ) : TapingEnd

  /** The user took the card away, and the work goes on without it. */
  data object Released : TapingEnd
}

/**
 * Where the copies of [added] are: [mine] are the add's own videos, in the order they run, and
 * [others] the tape's own videos that are made ready again first.
 */
@Immutable
data class TapingProgress(
  val added: AddPickedOutcome.Started,
  val mine: List<PreparingPart>,
  val others: List<PreparingPart>,
)

/**
 * Puts picked videos on a tape and follows the copies, for the grid. One is made for each holder,
 * and each add is a run of its own, so one that was released cannot write into the next.
 */
interface PickedTaping {
  /**
   * Adds [videos], reporting the copies to [onProgress] while they are made, and the videos that
   * did not fit to [onLeftOff] as soon as they are known, while the copies carry on. Returns when
   * the tape is done, or the user cancelled or released it.
   */
  suspend fun run(
    videos: List<VideoRef>,
    onto: Tape?,
    onProgress: (TapingProgress) -> Unit,
    onLeftOff: (AddPickedOutcome.Started) -> Unit,
  ): TapingEnd

  /** The card's own Cancel, while the card is up: the tape is left as it was. */
  fun cancel()

  /**
   * The work goes on without the card. What it reports from now on is not heard, and nothing undoes
   * the add any more: the videos stay on the tape whatever stops their copies.
   */
  fun release()
}
