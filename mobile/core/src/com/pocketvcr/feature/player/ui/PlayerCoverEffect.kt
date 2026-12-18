package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/**
 * Calls [onShown] when the player enters the composition, and [onCovered] when it leaves because another screen took its
 * place. Nothing is called when it leaves with [covered] false, as when Android makes the activity again for a new theme
 * or font size: the player is back at once, and the tape plays on.
 */
@Composable
internal fun PlayerCoverEffect(
  model: Any,
  covered: () -> Boolean,
  onShown: () -> Unit,
  onCovered: () -> Unit,
) {
  DisposableEffect(model) {
    onShown()
    onDispose { if (covered()) onCovered() }
  }
}
