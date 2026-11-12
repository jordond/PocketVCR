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
  /** The cassette is pulled in and the tape threaded. A slow load takes longer and never less. */
  val load: Duration = 2500.milliseconds,
  val playStart: Duration = 800.milliseconds,
  val resume: Duration = 300.milliseconds,
  val searchSettle: Duration = 400.milliseconds,
  val stop: Duration = 1200.milliseconds,
  val eject: Duration = 2500.milliseconds,
  /** A paused deck stops by itself to spare the tape (vcr-spec rule 4). */
  val pauseTimeout: Duration = 5.minutes,
  /** Winding the whole tape from one end to the other, whatever the video's length. */
  val fullWind: Duration = 6.seconds,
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
