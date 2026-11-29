package com.pocketvcr.core.model.tape

import androidx.compose.runtime.Immutable
import kotlin.time.Duration

/**
 * Places a video that plays on its tape: its [number] among the videos that play, from 1, and the counter
 * reading it [start]s at, counted over them.
 */
@Immutable
internal data class PlayingAt(
  val number: Int,
  val start: Duration,
)
