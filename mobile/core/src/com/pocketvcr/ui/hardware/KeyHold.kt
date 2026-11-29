package com.pocketvcr.ui.hardware

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalViewConfiguration
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class KeyHoldTracker {
  var holding = false
  var swallowsClick = false

  fun consumeClick(): Boolean = swallowsClick.also { swallowsClick = false }
}

/**
 * Reports a press that lasts as long as the platform's long press. The tap that ends such a press
 * still reaches the control's click, and its order against the release is not defined, so the
 * tracker swallows the next click until it arrives or the next press starts.
 */
@Composable
internal fun KeyHoldEffect(
  interactionSource: InteractionSource,
  hold: KeyHoldTracker,
  onHold: (held: Boolean) -> Unit,
) {
  val holdTimeout = LocalViewConfiguration.current.longPressTimeoutMillis
  val report by rememberUpdatedState(onHold)

  LaunchedEffect(interactionSource, holdTimeout) {
    var timer: Job? = null
    interactionSource.interactions.collect { interaction ->
      when (interaction) {
        is PressInteraction.Press -> {
          hold.swallowsClick = false
          timer?.cancel()
          timer =
            launch {
              delay(holdTimeout)
              hold.swallowsClick = true
              hold.holding = true
              report(true)
            }
        }
        is PressInteraction.Release, is PressInteraction.Cancel -> {
          timer?.cancel()
          if (hold.holding) {
            hold.holding = false
            report(false)
          }
        }
      }
    }
  }
  DisposableEffect(hold) {
    onDispose { if (hold.holding) report(false) }
  }
}
