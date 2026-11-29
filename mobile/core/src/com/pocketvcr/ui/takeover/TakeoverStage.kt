package com.pocketvcr.ui.takeover

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.deck.DeckTimings
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_readout_eject
import com.pocketvcr.resources.deck_readout_tape_in
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Duration

private val Timings = DeckTimings()

/**
 * Feeds the overlay a progress from 0 to 1 over each step's [length]. A new tape is on the shelf before the player
 * opens, so the insert starts at [Seating] for every tape.
 */
@Immutable
internal enum class TakeoverStage(
  val length: Duration,
) {
  Seating(Timings.loadSeat),
  Threading(Timings.loadThread),
  Unthreading(Timings.ejectUnthread),
  Unseating(Timings.ejectUnseat),
  ;

  /**
   * Gives null when the run is over.
   */
  val following: TakeoverStage?
    get() =
      when (this) {
        Seating -> Threading
        Unthreading -> Unseating
        Threading, Unseating -> null
      }

  val readout: StringResource?
    get() =
      when (this) {
        Seating, Threading -> Res.string.deck_readout_tape_in
        Unthreading, Unseating -> Res.string.deck_readout_eject
      }

  val reversed: Boolean
    get() = this == Unthreading || this == Unseating

  val forward: TakeoverStage
    get() =
      when (this) {
        Unthreading -> Threading
        Unseating -> Seating
        else -> this
      }
}

@Immutable
internal data class TakeoverTape(
  val label: String,
  val sleeveColor: SleeveColor,
)
