package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef

/** What happens once the dialog that names the videos left off is closed. */
@Immutable
internal sealed interface Proceed {
  /** Nothing is waiting. */
  data object Nothing : Proceed

  /** Put these on, which are the ones that fit. */
  data class Add(
    val videos: List<VideoRef>,
  ) : Proceed

  /** The videos that fitted failed to be made ready, so the tape is gone and there is nothing to shelve. */
  data object Lost : Proceed

  /**
   * They are on [tape] already, which now goes to the shelf. It is [stopped] when the copies were
   * stopped meanwhile, and a new tape is then shelved as it is and not played.
   */
  data class Shelve(
    val tape: TapeId,
    val stopped: Boolean = false,
  ) : Proceed
}

/** The dialog for videos left off because the tape or a guest's shelf is full. */
@Immutable
internal data class OverLimit(
  val bound: PickBound,
  val limit: Int,
  /** How many are going on. */
  val fit: Int,
  val leftOff: List<VideoRef>,
  val proceed: Proceed,
  /** The dialog belongs to the add whose card is up, so the card goes when it shows. Another add's card stays. */
  val endsTaping: Boolean = false,
)

/** The tape the grid was opened to add videos to. */
@Immutable
internal data class AddTarget(
  val tape: Tape,
)
