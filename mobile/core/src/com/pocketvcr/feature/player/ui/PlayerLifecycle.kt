package com.pocketvcr.feature.player.ui

/**
 * How far the player has got with its one tape, which only ever moves on: from [Leaving] it takes
 * nothing more before its deck session is [Closed]. A player that is cleared closes without leaving.
 */
internal enum class PlayerLifecycle {
  Live,
  Leaving,
  Closed,
  ;

  val leaving: Boolean
    get() = this >= Leaving
}
