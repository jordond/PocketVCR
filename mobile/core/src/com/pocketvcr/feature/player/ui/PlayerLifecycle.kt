package com.pocketvcr.feature.player.ui

/**
 * Tracks the player's progress with its one tape. It only moves forward: from [Leaving] it takes nothing more before
 * its deck session is [Closed]. A player that is cleared closes without leaving.
 */
internal enum class PlayerLifecycle {
  Live,
  Leaving,
  Closed,
  ;

  val leaving: Boolean
    get() = this >= Leaving
}
