package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.takeover.TakeoverStage

@Immutable
internal data class PlayerTakeover(
  val stage: TakeoverStage,
  /**
   * From 0 to 1. Call it while drawing.
   */
  val progress: () -> Float,
  /**
   * In root coordinates.
   */
  val origin: SleeveOrigin?,
  val reducedMotion: Boolean,
  /**
   * In root coordinates. Call it while laying out or drawing.
   */
  val deckBounds: () -> Rect?,
  /**
   * Fills the supply reel. Null with no wait.
   */
  val wound: (() -> Float)?,
)
