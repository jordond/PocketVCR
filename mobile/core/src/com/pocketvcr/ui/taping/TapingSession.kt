package com.pocketvcr.ui.taping

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.taping_headline
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import org.jetbrains.compose.resources.StringResource

@Stable
internal class SeveralActions(
  val cancel: () -> Unit,
  val keepBrowsing: () -> Unit,
)

/**
 * Holds at [TapingStage.Rolling] until the videos are all ready and each has had its beat. [cells] are the grid cells the pictures leave, in
 * order. [onto] is the name of the tape they are added to, or null when they make a new one.
 */
@Immutable
internal data class SeveralRun(
  val count: TapingCount,
  val videos: Int,
  val onto: String?,
  val cells: List<FlightCell?>,
  val actions: SeveralActions,
) {
  /**
   * Says the videos are gathered into a stack and wound on one beat each. An add of one video runs as a tape of one.
   */
  val gathers: Boolean
    get() = videos > 1
}

/**
 * Holds [cell] in root coordinates. [tape] is null until it has been made, and [landing] until the shelf has laid it
 * out.
 */
@Immutable
internal data class TapingRun(
  val stage: TapingStage,
  val print: SleevePrint,
  val cell: Rect?,
  val tape: TapeId? = null,
  val landing: SleeveOrigin? = null,
  /**
   * Says the stage has run its length and waits for what the next one needs.
   */
  val ended: Boolean = false,
  /**
   * Marks a run whose shelf did not say where the sleeve lands, so it goes on without a place.
   */
  val unplaced: Boolean = false,
  /**
   * Marks a video that could not be read: the run plays backwards and is dropped.
   */
  val rewinding: Boolean = false,
  val several: SeveralRun? = null,
  /**
   * Says the videos of an add of several have not all been wound on yet. [TapingStage.Rolling] waits for them.
   */
  val beatsPending: Boolean = false,
  /**
   * Holds what the stack of an add of several is drawn from. It outlives [several], which goes when the tape is made.
   */
  val gather: TapingGather? = null,
  /**
   * Counts the videos of the add that could not be read, as last heard.
   */
  val leftOff: Int = 0,
  /**
   * Says "Roll tape" where the tape lands in a deck.
   */
  val headline: StringResource = Res.string.taping_headline,
)

/**
 * Runs until the tape lies on the shelf, which does not play it. The grid or the shelf begins a run, and the host
 * tells it when each stage has run its length. It is lost with the process: a restored app shows the shelf with the
 * tape on it.
 */
@Stable
internal class TapingSession {
  var run: TapingRun? by mutableStateOf(null)
    private set

  /**
   * Holds a tape made with no run going, which the shelf tapes once it shows it.
   */
  var requested: TapeId? by mutableStateOf(null)
    private set

  /**
   * Means a run takes every tap and the back gesture.
   */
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

  fun beginMany(
    print: SleevePrint,
    cell: Rect?,
    several: SeveralRun,
  ) {
    requested = null
    val gather = if (several.gathers) TapingGather.of(several, print.sleeveColor) else null
    run =
      TapingRun(TapingStage.Printing, print, cell, several = several, beatsPending = gather != null, gather = gather)
  }

  fun progress(count: TapingCount) {
    val current = run?.takeIf { it.several != null } ?: return
    run = current.copy(several = current.several?.copy(count = count), leftOff = count.leftOff)
  }

  /**
   * Takes a picture read after the taping of several began, as when the first video's cell was not on the screen to
   * give it. A picture the sleeve has already is kept.
   */
  fun picture(picture: ImageBitmap) {
    val current = run?.takeIf { it.several != null && it.print.picture == null } ?: return
    run = current.copy(print = current.print.copy(picture = picture))
  }

  fun release() {
    run = null
  }

  /**
   * Says every video's beat has played, so [TapingStage.Rolling] can end once the tape is made.
   */
  fun beatsPlayed() {
    val current = run?.takeIf { it.beatsPending } ?: return
    run = current.copy(beatsPending = false).settled()
  }

  fun taped(tape: TapeId) {
    val current = run
    if (current == null) {
      requested = tape
    } else {
      run = current.copy(tape = tape, several = null).settled()
    }
  }

  fun accept() {
    requested = null
  }

  /**
   * Replaces the grid's guess with the print of [origin], which is the tape's own.
   */
  fun land(
    tape: TapeId,
    origin: SleeveOrigin,
  ) {
    val current = run?.takeIf { it.tape == tape } ?: return
    val print = origin.print.copy(picture = current.print.picture ?: origin.print.picture)
    val landed = current.copy(landing = origin, print = print).settled()
    if (landed != current) run = landed
  }

  fun goUnplaced() {
    run = run?.copy(unplaced = true)?.settled()
  }

  /**
   * Moves on unless the run waits for the tape or for its place on the shelf.
   */
  fun stageEnded(stage: TapingStage) {
    val current = run?.takeIf { it.stage == stage && !it.rewinding } ?: return
    run = current.copy(ended = true).settled()
  }

  fun skip() {
    if (run?.stage?.skippable == true) run = null
  }

  /**
   * Plays the run backwards from where it is, for a video that could not be read. The host then clears it.
   */
  fun rewind() {
    val current = run?.takeIf { it.tape == null } ?: return
    run = current.copy(rewinding = true)
  }

  fun clear() {
    run = null
  }

  // Null once the tape lies on the shelf and nothing is drawn any more.
  private fun TapingRun.settled(): TapingRun? {
    if (!ended || rewinding) return this
    val next = stage.following
    return when {
      stage == TapingStage.Rolling && (tape == null || beatsPending) -> this
      stage == TapingStage.Sleeving && landing == null && !unplaced -> this
      next == null -> null
      else -> copy(stage = next, ended = false)
    }
  }
}
