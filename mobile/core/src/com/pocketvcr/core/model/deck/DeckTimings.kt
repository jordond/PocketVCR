package com.pocketvcr.core.model.deck

import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Every value is an estimate (docs/specs/vcr.md marks each `[E]`). The animations take their length from the
 * same values, so the two cannot disagree.
 */
@Immutable
internal data class DeckTimings(
  // A slow load takes longer and never less.
  val loadSeat: Duration = 2400.milliseconds,
  // How far into seating the cassette lands in the well, which is felt. The lid shuts after it.
  val loadLand: Duration = 1872.milliseconds,
  val loadThread: Duration = 2175.milliseconds,
  val playStart: Duration = 800.milliseconds,
  val resume: Duration = 300.milliseconds,
  val searchSettle: Duration = 400.milliseconds,
  // The picture stays unsteady for this long after play starts.
  val playLockIn: Duration = 1000.milliseconds,
  val stop: Duration = 1200.milliseconds,
  val ejectUnthread: Duration = 600.milliseconds,
  val ejectUnseat: Duration = 500.milliseconds,
  // A paused deck stops by itself to spare the tape (docs/specs/vcr.md, rule 4).
  val pauseTimeout: Duration = 5.minutes,
  // From one end of the tape to the other, whatever the video's length.
  val fullWind: Duration = 6.seconds,
  // The most the tape is given to rewind to the start as the cassette is ejected.
  val ejectRewind: Duration = 1.seconds,
  val indexWindMinimum: Duration = 700.milliseconds,
  // Index back within this of a video's start goes to the previous video, not to this one's start.
  val indexBackWindow: Duration = 3.seconds,
  val windTick: Duration = 50.milliseconds,
  val counterTick: Duration = 100.milliseconds,
  val searchRate: Float = 3f,
  val heldSearchRate: Float = 7f,
)
