package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.DeckPhase
import com.pocketvcr.core.domain.deck.MechanismStep
import com.pocketvcr.ui.components.takeover.TakeoverStage

internal fun MechanismStep.takeoverStage(): TakeoverStage =
  when (this) {
    MechanismStep.Seating -> TakeoverStage.Seating
    MechanismStep.Threading -> TakeoverStage.Threading
    MechanismStep.Unthreading -> TakeoverStage.Unthreading
    MechanismStep.Unseating -> TakeoverStage.Unseating
  }

/**
 * Decides which step of the takeover the player shows. The first step is held while the
 * Model waits before the deck is given the tape, and every step follows the deck's phase.
 */
internal class TakeoverGate {
  private var holding = false
  private var skipped = false

  /** The tape is held at the first step until the deck starts it. */
  fun begin() {
    holding = true
  }

  /** The deck has taken the tape or the load failed, so the deck's phase leads from here. */
  fun handOff() {
    holding = false
  }

  /** Hides the rest of the insert. The eject cannot be skipped. */
  fun skip(current: TakeoverStage?) {
    if (current == TakeoverStage.Seating || current == TakeoverStage.Threading) skipped = true
  }

  fun reset() {
    skipped = false
  }

  /**
   * While [leaving], a deck that has no phase keeps the step on show, so the player is never bare
   * between the deck emptying and the screen going.
   */
  fun stage(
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
