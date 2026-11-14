package com.pocketvcr.ui.navigation

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.taping.TapingStage

/**
 * One video on its way to the shelf: the [stage] it is at, what its sleeve says ([print]),
 * the grid [cell] its picture left, in root coordinates, the [tape] once it has been made and the
 * sleeve on the shelf it lands on ([landing]) once the shelf has laid that out.
 */
@Immutable
data class TapingRun(
  val stage: TapingStage,
  val print: SleevePrint,
  val cell: Rect?,
  val tape: TapeId? = null,
  val landing: SleeveOrigin? = null,
  /** The stage has run its length and waits for what the next one needs. */
  val ended: Boolean = false,
  /** The shelf did not say where the sleeve lands, so the run goes on without a place. */
  val unplaced: Boolean = false,
  /** The video could not be read, so the run plays backwards and is dropped. */
  val rewinding: Boolean = false,
  /** The tape lies on the shelf, and the shelf plays it. Nothing is drawn any more. */
  val finished: Boolean = false,
)

/**
 * The taping that is drawn above every screen. The grid or the shelf begins a run, the host
 * tells it when each stage has run its length, and the shelf plays the tape when it has finished.
 * It is lost with the process: a restored app shows the shelf with the tape on it.
 */
@Stable
class TapingSession {
  var run: TapingRun? by mutableStateOf(null)
    private set

  /** A tape that was made with no run going, which the shelf tapes once it shows it. */
  var requested: TapeId? by mutableStateOf(null)
    private set

  /** A run is on the screen, where it takes every tap and the back gesture. */
  val showing: Boolean
    get() = run?.finished == false

  fun begin(
    print: SleevePrint,
    cell: Rect?,
    tape: TapeId? = null,
  ) {
    requested = null
    run = TapingRun(TapingStage.Printing, print, cell, tape)
  }

  /** The run's video is now [tape]. With no run, the shelf is asked to tape it. */
  fun taped(tape: TapeId) {
    val current = run
    if (current == null || current.finished) {
      run = null
      requested = tape
    } else {
      run = current.copy(tape = tape).settled()
    }
  }

  /** The shelf has taken the [requested] tape in hand. */
  fun accept() {
    requested = null
  }

  /** The shelf laid out the sleeve of [tape] at [origin]. Its print is the tape's own, so it replaces the grid's guess. */
  fun land(
    tape: TapeId,
    origin: SleeveOrigin,
  ) {
    val current = run?.takeIf { it.tape == tape && !it.finished } ?: return
    val print = origin.print.copy(picture = current.print.picture ?: origin.print.picture)
    val landed = current.copy(landing = origin, print = print).settled()
    if (landed != current) run = landed
  }

  /** The host waited long enough for the shelf to say where the sleeve lands. */
  fun goUnplaced() {
    run = run?.copy(unplaced = true)?.settled()
  }

  /** [stage] has run its length. The run moves on unless it waits for the tape or for its place on the shelf. */
  fun stageEnded(stage: TapingStage) {
    val current = run?.takeIf { it.stage == stage && !it.rewinding && !it.finished } ?: return
    run = current.copy(ended = true).settled()
  }

  /** Jumps to the tape lying on the shelf, which only a tape that has been made can do. */
  fun skip() {
    val current = run?.takeIf { it.stage.skippable && !it.finished } ?: return
    run = current.copy(stage = TapingStage.Landed, finished = true)
  }

  /** The video could not be read. The run plays backwards from where it is, and the host then clears it. */
  fun rewind() {
    val current = run?.takeIf { it.tape == null && !it.finished } ?: return
    run = current.copy(rewinding = true)
  }

  fun clear() {
    run = null
  }

  private fun TapingRun.settled(): TapingRun {
    if (!ended || rewinding || finished) return this
    val next = stage.following
    return when {
      stage == TapingStage.Rolling && tape == null -> this
      stage == TapingStage.Sleeving && landing == null && !unplaced -> this
      next == null -> copy(finished = true)
      else -> copy(stage = next, ended = false)
    }
  }
}
