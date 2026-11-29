package com.pocketvcr.ui.taping

import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Feeds the overlay a progress from 0 to 1 over each step's [length], and holds [Rolling] at 1 until the tape has been
 * made.
 */
@Immutable
internal enum class TapingStage(
  val length: Duration,
) {
  Printing(650.milliseconds),
  Rolling(1150.milliseconds),
  Sleeving(950.milliseconds),
  Shelving(550.milliseconds),
  Landed(500.milliseconds),
  ;

  /**
   * Gives null when the run is over.
   */
  val following: TapingStage?
    get() = entries.getOrNull(ordinal + 1)

  val start: Duration
    get() = entries.take(ordinal).fold(Duration.ZERO) { sum, stage -> sum + stage.length }

  /**
   * Cross-fades the two sleeves with [reducedMotion], so the shelf's is there from [Shelving].
   */
  fun onShelf(reducedMotion: Boolean): Boolean = this >= if (reducedMotion) Shelving else Landed

  val skippable: Boolean
    get() = this >= Sleeving
}

@Immutable
internal data class TapingMoment(
  val stage: TapingStage,
  val progress: Float,
)

internal fun tapingMoment(elapsed: Duration): TapingMoment {
  val stage = TapingStage.entries.lastOrNull { it.start <= elapsed } ?: TapingStage.Printing
  return TapingMoment(stage, ((elapsed - stage.start) / stage.length).toFloat().coerceIn(0f, 1f))
}
