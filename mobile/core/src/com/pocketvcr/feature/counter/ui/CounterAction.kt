package com.pocketvcr.feature.counter.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect

@Immutable
internal sealed interface CounterAction {
  data object Pick : CounterAction

  /**
   * In root coordinates: where a new tape's sleeve lands.
   */
  data class PlaceTelevision(
    val bounds: Rect,
  ) : CounterAction
}
