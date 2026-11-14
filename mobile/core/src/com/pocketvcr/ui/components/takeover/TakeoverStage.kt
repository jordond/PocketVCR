package com.pocketvcr.ui.components.takeover

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.deck.DeckTimings
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_readout_eject
import com.pocketvcr.resources.deck_readout_tape_in
import com.pocketvcr.ui.theme.SleeveColor
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val Timings = DeckTimings()
private val ConvertingLength = 1800.milliseconds

/**
 * The steps of the tape insert takeover and of the eject that reverses it. Each
 * step lasts [length]; the host feeds the overlay a progress from 0 to 1 over that time.
 */
@Immutable
internal enum class TakeoverStage(
  val length: Duration,
) {
  Converting(ConvertingLength),
  Seating(Timings.loadSeat),
  Threading(Timings.loadThread),
  Unthreading(Timings.ejectUnthread),
  Unseating(Timings.ejectUnseat),
  ;

  /** The step the host moves to when this one reaches full progress, or null when the run is over. */
  val following: TakeoverStage?
    get() =
      when (this) {
        Converting -> Seating
        Seating -> Threading
        Unthreading -> Unseating
        Threading, Unseating -> null
      }

  /** What the deck's display says through the whole step, on the overlay's deck and the player's alike. */
  val readout: StringResource?
    get() =
      when (this) {
        Converting -> null
        Seating, Threading -> Res.string.deck_readout_tape_in
        Unthreading, Unseating -> Res.string.deck_readout_eject
      }

  val reversed: Boolean
    get() = this == Unthreading || this == Unseating

  /** The step this one plays backwards, or itself when it plays forwards. */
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
  val picture: ImageBitmap? = null,
)
