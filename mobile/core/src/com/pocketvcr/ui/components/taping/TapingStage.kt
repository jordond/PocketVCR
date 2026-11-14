package com.pocketvcr.ui.components.taping

import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * The steps that turn a picked video into a tape on the shelf: its sleeve is printed, the
 * tape is rolled, the tape goes into the sleeve, the sleeve goes onto the shelf, and it rests there
 * before the shelf plays it. Each step lasts [length]; the host feeds the overlay a progress from 0
 * to 1 over that time, and holds [Rolling] at 1 until the tape has been made.
 */
@Immutable
enum class TapingStage(
  val length: Duration,
) {
  Printing(650.milliseconds),
  Rolling(1150.milliseconds),
  Sleeving(950.milliseconds),
  Shelving(550.milliseconds),
  Landed(500.milliseconds),
  ;

  /** The step the host moves to when this one reaches full progress, or null when the run is over. */
  val following: TapingStage?
    get() = entries.getOrNull(ordinal + 1)

  /** How long the run has lasted when this step starts, with no hold. */
  val start: Duration
    get() = entries.take(ordinal).fold(Duration.ZERO) { sum, stage -> sum + stage.length }

  /**
   * Whether the shelf draws the new sleeve itself, so the overlay no longer draws its copy. With
   * [reducedMotion] the two cross-fade, so the shelf's is there from [Shelving].
   */
  fun onShelf(reducedMotion: Boolean): Boolean = this >= if (reducedMotion) Shelving else Landed

  /** A tap skips to the tape lying on the shelf once it has been made, which is from [Sleeving] on. */
  val skippable: Boolean
    get() = this >= Sleeving
}

/** A stage and how far through it a run is. */
@Immutable
internal data class TapingMoment(
  val stage: TapingStage,
  val progress: Float,
)

/** Where a run that has gone on for [elapsed] with no hold is. */
internal fun tapingMoment(elapsed: Duration): TapingMoment {
  val stage = TapingStage.entries.lastOrNull { it.start <= elapsed } ?: TapingStage.Printing
  return TapingMoment(stage, ((elapsed - stage.start) / stage.length).toFloat().coerceIn(0f, 1f))
}
