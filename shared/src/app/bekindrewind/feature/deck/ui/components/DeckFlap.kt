package app.bekindrewind.feature.deck.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.bekindrewind.core.domain.deck.DeckPhase
import app.bekindrewind.core.domain.deck.MechanismStep
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.ui.ktx.rememberPhaseProgress
import kotlin.time.Duration

/**
 * How far the slot's flap has swung shut, from 0 (open) to 1 (shut). It is shut whenever a tape
 * is seated, and swings with the deck's own seating and unseating steps. Call it in the draw phase.
 */
@Composable
internal fun rememberFlap(
  transport: Transport,
  phase: DeckPhase?,
): () -> Float {
  val progress = rememberPhaseProgress(phase, phase?.length ?: Duration.ZERO)
  return remember(transport, phase, progress) {
    {
      when (phase?.step) {
        MechanismStep.Seating -> progress()
        MechanismStep.Unseating -> 1f - progress()
        MechanismStep.Threading, MechanismStep.Unthreading -> 1f
        null -> if (transport == Transport.Empty || transport == Transport.Loading) 0f else 1f
      }
    }
  }
}
