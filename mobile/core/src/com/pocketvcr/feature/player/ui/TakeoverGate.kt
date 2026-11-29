package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.model.deck.DeckPhase
import com.pocketvcr.core.model.deck.MechanismStep
import com.pocketvcr.ui.takeover.TakeoverStage
import kotlin.time.TimeSource

internal fun MechanismStep.takeoverStage(): TakeoverStage =
  when (this) {
    MechanismStep.Seating -> TakeoverStage.Seating
    MechanismStep.Threading -> TakeoverStage.Threading
    MechanismStep.Unthreading -> TakeoverStage.Unthreading
    MechanismStep.Unseating -> TakeoverStage.Unseating
  }

internal class TakeoverGate(
  private val timeSource: TimeSource.WithComparableMarks,
) {
  private var holding = false
  private var skipped = false
  private var markedStage: TakeoverStage? = null
  private var markedStep: MechanismStep? = null

  fun begin() {
    holding = true
  }

  fun handOff() {
    holding = false
  }

  /**
   * The eject cannot be skipped.
   */
  fun skip(current: TakeoverStage?) {
    if (current == TakeoverStage.Seating || current == TakeoverStage.Threading) skipped = true
  }

  fun reset() {
    skipped = false
  }

  /**
   * Gives [load] with the step on show for [phase]. A new step restarts the overlay's progress, and its start is kept
   * so a recreated screen can resume it.
   */
  fun cover(
    load: PlayerLoadState,
    phase: DeckPhase?,
    leaving: Boolean,
  ): PlayerLoadState {
    val stage = stage(phase, load.failed, load.takeover, leaving)
    val step = if (stage == null) null else phase?.step ?: markedStep
    if (stage == markedStage && step == markedStep) return load.copy(takeover = stage)
    markedStage = stage
    markedStep = step
    return load.copy(takeover = stage, takeoverStartedAt = timeSource.markNow())
  }

  /**
   * While [leaving], a deck that has no phase keeps the step on show, so the player is never bare
   * between the deck emptying and the screen going.
   */
  private fun stage(
    phase: DeckPhase?,
    failed: Boolean,
    current: TakeoverStage?,
    leaving: Boolean,
  ): TakeoverStage? {
    if (failed) return null
    if (phase != null) holding = false
    if (phase == null && !holding) return current.takeIf { leaving }
    val stage = phase?.step?.takeoverStage() ?: TakeoverStage.Seating
    return if (skipped && !stage.reversed) null else stage
  }
}
