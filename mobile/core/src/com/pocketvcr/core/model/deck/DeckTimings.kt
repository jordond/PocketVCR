package com.pocketvcr.core.model.deck

import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Every value is an estimate. The animations take their length from the
 * same values, so the two cannot disagree.
 */
@Immutable
internal data class DeckTimings(
  // A slow load takes longer and never less.
  val loadSeat: Duration = 2400.milliseconds,
  // Time into seating when the cassette lands in the well. The landing is felt, and the lid shuts after it.
  val loadLand: Duration = 1872.milliseconds,
  val loadThread: Duration = 2175.milliseconds,
  val playStart: Duration = 800.milliseconds,
  val resume: Duration = 300.milliseconds,
  val searchSettle: Duration = 400.milliseconds,
  // The picture stays unsteady for this long after play starts.
  val playLockIn: Duration = 1000.milliseconds,
  val stop: Duration = 1200.milliseconds,
  val ejectUnthread: Duration = 900.milliseconds,
  val ejectUnseat: Duration = 1300.milliseconds,
  // A paused deck stops by itself to spare the tape.
  val pauseTimeout: Duration = 5.minutes,
  // From one end of the tape to the other, whatever the video's length.
  val fullWind: Duration = 6.seconds,
  // Longest time the tape gets to rewind to the start while the cassette is ejected.
  val ejectRewind: Duration = 1.seconds,
  val indexWindMinimum: Duration = 700.milliseconds,
  // Index back within this of a video's start goes to the previous video, not to this one's start.
  val indexBackWindow: Duration = 3.seconds,
  val windTick: Duration = 50.milliseconds,
  val counterTick: Duration = 100.milliseconds,
  val searchRate: Float = 3f,
  val heldSearchRate: Float = 7f,
)
