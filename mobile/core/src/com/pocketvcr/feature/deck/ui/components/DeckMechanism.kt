package com.pocketvcr.feature.deck.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.pocketvcr.core.domain.deck.DeckPhase
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.feature.deck.ui.takeoverStage
import com.pocketvcr.ui.components.CassetteReels
import com.pocketvcr.ui.components.takeover.Mechanism
import com.pocketvcr.ui.ktx.rememberPhaseProgress
import kotlin.time.Duration

/** What the deck's mechanism is doing to the cassette in its well. Each is read while drawing. */
@Immutable
internal class DeckMechanism(
  /** How far the lid has swung shut, from 0 (open) to 1 (shut). */
  val lid: () -> Float,
  /** The turns the spindles have added to the hubs, engaging them and threading the tape. */
  val reels: CassetteReels,
)

/** The mechanism at rest: the lid shut and the tape threaded with a tape [loaded], and open without. */
internal fun restingDeckMechanism(loaded: Boolean): DeckMechanism =
  DeckMechanism(
    lid = { if (loaded) 1f else 0f },
    reels =
      CassetteReels(
        supplyTurns = { if (loaded) Mechanism.SupplyTurnsLoaded else 0f },
        takeUpTurns = { if (loaded) Mechanism.TakeUpTurnsLoaded else 0f },
      ),
  )

/**
 * The lid and the spindles of the player's deck. The lid is shut and the tape is
 * threaded whenever a tape is loaded, and both move with the deck's own seating, threading,
 * unthreading and unseating steps, on the curves the takeover draws its deck with.
 */
@Composable
internal fun rememberDeckMechanism(
  transport: Transport,
  phase: DeckPhase?,
): DeckMechanism {
  val progress = rememberPhaseProgress(phase, phase?.length ?: Duration.ZERO)
  return remember(transport, phase, progress) {
    val stage = phase?.step?.takeoverStage()
    val loaded = transport != Transport.Empty && transport != Transport.Loading
    if (stage == null) {
      restingDeckMechanism(loaded)
    } else {
      DeckMechanism(
        lid = { Mechanism.lid(stage, progress()) },
        reels =
          CassetteReels(
            supplyTurns = { Mechanism.supplyTurns(stage, progress()) },
            takeUpTurns = { Mechanism.takeUpTurns(stage, progress()) },
          ),
      )
    }
  }
}
