package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.tape.TapeId

internal sealed interface TapingOutcome {
  /**
   * Every video that could be is on [tape], ready.
   */
  data class Taped(
    val tape: TapeId,
  ) : TapingOutcome

  /**
   * Nothing is shelved.
   */
  data object AllFailed : TapingOutcome

  data object Cancelled : TapingOutcome

  data object ShelfFull : TapingOutcome

  /**
   * Named when the add is committed, while [added]'s copies go on.
   */
  data class LeftOff(
    val added: AddPickedOutcome.Started,
  ) : TapingOutcome

  /**
   * The system or the cover's Cancel stopped the copies, which leaves the videos on [tape], not ready.
   */
  data class Stopped(
    val tape: TapeId,
  ) : TapingOutcome

  /**
   * The user took the card away, and the work goes on without it.
   */
  data object Released : TapingOutcome
}
