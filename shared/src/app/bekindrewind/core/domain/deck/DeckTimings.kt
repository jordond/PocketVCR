package app.bekindrewind.core.domain.deck

import androidx.compose.runtime.Immutable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * How long the mechanism takes. The durations are estimates (vcr-spec marks every one [E]) and
 * the animations take their length from the same values, so the two cannot disagree.
 */
@Immutable
data class DeckTimings(
  /** The cassette is pulled in and the flap shuts. A slow load takes longer and never less. */
  val loadSeat: Duration = 1200.milliseconds,
  val loadThread: Duration = 1500.milliseconds,
  val playStart: Duration = 800.milliseconds,
  val resume: Duration = 300.milliseconds,
  val searchSettle: Duration = 400.milliseconds,
  /** The picture stays unsteady for this long after play starts. */
  val playLockIn: Duration = 1000.milliseconds,
  val stop: Duration = 1200.milliseconds,
  val ejectUnthread: Duration = 750.milliseconds,
  val ejectUnseat: Duration = 600.milliseconds,
  /** A paused deck stops by itself to spare the tape (vcr-spec rule 4). */
  val pauseTimeout: Duration = 5.minutes,
  /** Winding the whole tape from one end to the other, whatever the video's length. */
  val fullWind: Duration = 6.seconds,
  /** The most the tape is given to rewind to the start as the cassette is ejected. */
  val ejectRewind: Duration = 1.seconds,
  val windTick: Duration = 50.milliseconds,
  val counterTick: Duration = 100.milliseconds,
  val searchRate: Float = 3f,
  val heldSearchRate: Float = 7f,
)

@Immutable
data class DeckSettings(
  val autoPlay: Boolean = true,
  val autoRewind: Boolean = true,
)
