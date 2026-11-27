package com.pocketvcr.ui.navigation

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.taping_headline
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.taping.FlightCell
import com.pocketvcr.ui.components.taping.TapingCount
import com.pocketvcr.ui.components.taping.TapingStage
import org.jetbrains.compose.resources.StringResource

/** What the user can do while several videos are made ready: stop and put the tape back, or leave it running. */
@Stable
class SeveralActions(
  val cancel: () -> Unit,
  val keepBrowsing: () -> Unit,
)

/**
 * The taping of several videos onto one tape, which holds at [TapingStage.Rolling] until they are
 * all ready. [cells] are the grid cells the pictures leave, in order, [onto] is the name of the
 * tape they are added to, or null when they make a new one, and [videos] is how many there are.
 */
@Immutable
data class SeveralRun(
  val count: TapingCount,
  val videos: Int,
  val onto: String?,
  val cells: List<FlightCell?>,
  val actions: SeveralActions,
)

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
  /** Set while several videos are made ready, and cleared when the tape has been made. */
  val several: SeveralRun? = null,
  /** What the run says above the tape: "Shelve it", or "Roll tape" where it lands in a deck. */
  val headline: StringResource = Res.string.taping_headline,
)

/**
 * The taping that is drawn above every screen. The grid or the shelf begins a run, the host
 * tells it when each stage has run its length, and the run ends with the tape lying on the shelf,
 * which does not play it. It is lost with the process: a restored app shows the shelf with
 * the tape on it.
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
    get() = run != null

  fun begin(
    print: SleevePrint,
    cell: Rect?,
    tape: TapeId? = null,
    headline: StringResource = Res.string.taping_headline,
  ) {
    requested = null
    run = TapingRun(TapingStage.Printing, print, cell, tape, headline = headline)
  }

  /** Begins the taping of several videos, which holds until [taped] says they are all on the tape. */
  fun beginMany(
    print: SleevePrint,
    cell: Rect?,
    several: SeveralRun,
  ) {
    requested = null
    run = TapingRun(TapingStage.Printing, print, cell, several = several)
  }

  /** The videos are being made ready: [count] is how far they have got. */
  fun progress(count: TapingCount) {
    val current = run?.takeIf { it.several != null } ?: return
    run = current.copy(several = current.several?.copy(count = count))
  }

  /**
   * The sleeve's [picture] was read after the taping of several began, as it is when the first
   * video's cell was not on the screen to give it. A picture the sleeve has already is kept.
   */
  fun picture(picture: ImageBitmap) {
    val current = run?.takeIf { it.several != null && it.print.picture == null } ?: return
    run = current.copy(print = current.print.copy(picture = picture))
  }

  /** The user left the work running. The tape is on the shelf, and the card goes. */
  fun release() {
    run = null
  }

  /** The run's video is now [tape]. With no run, the shelf is asked to tape it. */
  fun taped(tape: TapeId) {
    val current = run
    if (current == null) {
      requested = tape
    } else {
      run = current.copy(tape = tape, several = null).settled()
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
    val current = run?.takeIf { it.tape == tape } ?: return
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
    val current = run?.takeIf { it.stage == stage && !it.rewinding } ?: return
    run = current.copy(ended = true).settled()
  }

  /** Jumps to the tape lying on the shelf, which only a tape that has been made can do. */
  fun skip() {
    if (run?.stage?.skippable == true) run = null
  }

  /** The video could not be read. The run plays backwards from where it is, and the host then clears it. */
  fun rewind() {
    val current = run?.takeIf { it.tape == null } ?: return
    run = current.copy(rewinding = true)
  }

  fun clear() {
    run = null
  }

  /** The run as its stage allows it to go on, or null once the tape lies on the shelf and nothing is drawn any more. */
  private fun TapingRun.settled(): TapingRun? {
    if (!ended || rewinding) return this
    val next = stage.following
    return when {
      stage == TapingStage.Rolling && tape == null -> this
      stage == TapingStage.Sleeving && landing == null && !unplaced -> this
      next == null -> null
      else -> copy(stage = next, ended = false)
    }
  }
}
