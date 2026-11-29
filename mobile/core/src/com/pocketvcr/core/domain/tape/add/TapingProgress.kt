package com.pocketvcr.core.domain.tape.add

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.prepare.PreparingPart

/**
 * Holds where the copies of [added] are: [mine] are the add's own videos, in the order they run, and [others] the
 * tape's own videos that are made ready again first.
 */
@Immutable
internal data class TapingProgress(
  val added: AddPickedOutcome.Started,
  val mine: List<PreparingPart>,
  val others: List<PreparingPart>,
)
