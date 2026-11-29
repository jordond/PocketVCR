package com.pocketvcr.feature.player.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.pocketvcr.core.model.deck.DeckPhase
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.designsystem.motion.rememberPhaseProgress
import com.pocketvcr.feature.player.ui.takeoverStage
import com.pocketvcr.ui.hardware.cassette.CassetteReels
import com.pocketvcr.ui.takeover.TakeoverMechanism
import kotlin.time.Duration

/**
 * Read [lid] and [reels] only while drawing.
 */
@Immutable
internal class MechanismPose(
  /**
   * 0 is open, 1 is shut.
   */
  val lid: () -> Float,
  val reels: CassetteReels,
)

internal fun restingMechanismPose(loaded: Boolean): MechanismPose =
  MechanismPose(
    lid = { if (loaded) 1f else 0f },
    reels =
      CassetteReels(
        supplyTurns = { if (loaded) TakeoverMechanism.SupplyTurnsLoaded else 0f },
        takeUpTurns = { if (loaded) TakeoverMechanism.TakeUpTurnsLoaded else 0f },
      ),
  )

@Composable
internal fun rememberMechanismPose(
  transport: Transport,
  phase: DeckPhase?,
): MechanismPose {
  val progress = rememberPhaseProgress(phase, phase?.length ?: Duration.ZERO)
  return remember(transport, phase, progress) {
    val stage = phase?.step?.takeoverStage()
    val loaded = transport.loaded
    if (stage == null) {
      restingMechanismPose(loaded)
    } else {
      MechanismPose(
        lid = { TakeoverMechanism.lid(stage, progress()) },
        reels =
          CassetteReels(
            supplyTurns = { TakeoverMechanism.supplyTurns(stage, progress()) },
            takeUpTurns = { TakeoverMechanism.takeUpTurns(stage, progress()) },
          ),
      )
    }
  }
}
