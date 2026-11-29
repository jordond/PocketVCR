package com.pocketvcr.core.model.tape

import kotlin.time.Duration.Companion.seconds

internal object TapeLimits {
  const val MostVideos = 12

  const val FramesPerSecond = 30

  // So that at least half of a later video is clear of the join.
  val ShortestPart = 2.seconds

  // How long a taken-off video, or the order before a move, can be put back.
  val UndoWindow = 8.seconds
}
