package com.pocketvcr.feature.library.ui.grid

import androidx.compose.ui.graphics.ImageBitmap
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.ShelfNotices
import com.pocketvcr.core.domain.tape.add.AddPickedOutcome
import com.pocketvcr.core.domain.tape.add.PickedTaping
import com.pocketvcr.core.domain.tape.add.TapingOutcome
import com.pocketvcr.core.domain.tape.add.TapingProgress
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.State
import com.pocketvcr.ui.taping.TapingCount
import com.pocketvcr.ui.taping.tapingCount
import com.pocketvcr.ui.taping.tapingStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private val Log = Logger.withTag("GridTaping")

internal class GridTaping(
  private val taping: PickedTaping,
  private val notices: ShelfNotices,
  private val scope: CoroutineScope,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
  private val emit: (Event) -> Unit,
  private val pictureOf: suspend (DeviceVideo) -> ImageBitmap?,
  private val labelOf: suspend (Tape) -> ImageBitmap?,
) {
  var openedForBrowsed = false

  private var runs = 0

  // Number of the add whose card is showing, or 0.
  private var run = 0

  fun cancel() = taping.cancel()

  fun keepBrowsing() {
    taping.release()
    run = 0
    updateState {
      it.copy(
        taping = null,
        sleeve = null,
        card = null,
        picked = emptyList(),
        inCloud = emptySet(),
        selecting = it.target != null,
      )
    }
    if (state.value.target != null) emit(Event.Leave) else leaveIfRefused()
  }

  /**
   * Closes back to the shelf a grid the shelf opened for its picker's videos, when that taping ends
   * with no tape to show: the user never looked at that grid for itself. A grid the user opened
   * stays, and so does one where another taping is up.
   */
  fun leaveIfRefused() {
    if (leavesRefused) emit(Event.Leave)
  }

  private val leavesRefused: Boolean
    get() {
      val current = state.value
      return openedForBrowsed && current.taping == null && current.content == VideoGridContent.Refused
    }

  /**
   * Leaves a grid that has nothing else to show, and then the shelf says that none could be played,
   * since what this screen says goes with it.
   */
  fun end(event: Event) {
    if (!leavesRefused) {
      emit(event)
      return
    }
    if (event == Event.AllFailed) notices.post(ShelfNotice.NoneCouldBePlayed) else emit(event)
    emit(Event.Leave)
  }

  /**
   * Puts [videos] on [onto], or on a new tape named with [label].
   */
  fun start(
    videos: List<VideoRef>,
    onto: Tape?,
    label: NewLabel? = null,
  ) {
    val first = if (onto == null) state.value.videos.firstOrNull { it.video == videos.firstOrNull() } else null
    updateState {
      it.copy(
        taping = tapingStart(total = videos.size, held = onto?.parts?.size ?: 0),
        sleeve = TapingCardSleeve(first),
      )
    }
    val mine = ++runs
    run = mine
    scope.launch { picture(mine, first, onto) }
    scope.launch {
      var leftOffShown = false
      val end =
        taping.run(
          videos,
          onto,
          onProgress = { progress ->
            updateState { if (it.taping == null || mine != run) it else it.copy(taping = progress.count) }
          },
          onLeftOff = {
            leftOffShown = true
            leaveOff(mine, it)
          },
          label = label,
        )
      // A run that was released, or that another add has followed, only closes what it opened.
      val current = mine == run
      when (end) {
        is TapingOutcome.Taped -> {
          if (!leftOffShown && current) finish(end.tape)
        }
        TapingOutcome.AllFailed -> {
          if (leftOffShown) {
            lose(current)
          } else if (current) {
            stopTaping(Event.AllFailed)
          }
        }
        TapingOutcome.Cancelled -> {
          if (current) stopTaping(Event.Cancelled)
        }
        // What was added stays on the tape, so it is shelved as it is, and a second tap cannot make it again.
        is TapingOutcome.Stopped -> {
          if (leftOffShown) {
            stop(current)
          } else if (current) {
            finish(end.tape, stopped = true)
          }
        }
        TapingOutcome.ShelfFull -> {
          if (current) stopTaping(Event.OpenGate(Gate.Shelf))
        }
        is TapingOutcome.LeftOff -> {
          leaveOff(mine, end.added)
        }
        TapingOutcome.Released -> {}
      }
    }
  }

  private suspend fun picture(
    mine: Int,
    first: DeviceVideo?,
    onto: Tape?,
  ) {
    val picture =
      nullOnFailure(Log, "Could not read the taping card's picture") {
        if (onto != null) labelOf(onto) else first?.let { pictureOf(it) }
      } ?: return
    updateState {
      if (mine == run && it.sleeve != null) {
        it.copy(sleeve = it.sleeve.copy(picture = picture), card = it.card?.pictured(picture))
      } else {
        it
      }
    }
  }

  /**
   * Stops the taping for the dialog while what was added goes on being made ready. The tape is
   * shelved when the dialog closes, unless every copy failed meanwhile ([lose]) or the card was taken
   * away, when the dialog only closes.
   */
  private fun leaveOff(
    mine: Int,
    added: AddPickedOutcome.Started,
  ) {
    val current = mine == run
    val limits = state.value.limits.copy(picked = 0, onTape = added.held + added.total)
    val proceed = if (added.total == 0 || !current) OverLimitProceed.Nothing else OverLimitProceed.Shelve(added.tape)
    val dialog = leftOffDialog(limits, added.total, added.leftOff, proceed, endsTaping = current)
    updateState {
      it.copy(
        taping = if (current) null else it.taping,
        sleeve = if (current) null else it.sleeve,
        card = if (current) null else it.card,
        overLimit = dialog,
      )
    }
  }

  /**
   * Handles a tape that is gone because no video could be made ready. The dialog says so when it
   * closes. Once it has, or when it was another run's, the shelf says it, since nothing here will.
   */
  private fun lose(current: Boolean) {
    if (current && state.value.overLimit != null) {
      updateState { it.copy(overLimit = it.overLimit?.copy(proceed = OverLimitProceed.Lost)) }
    } else {
      notices.post(ShelfNotice.NoneCouldBePlayed)
    }
  }

  // The tape the dialog shelves when it closes is not played.
  private fun stop(current: Boolean) {
    if (!current) return
    updateState { state ->
      val shelve = state.overLimit?.proceed as? OverLimitProceed.Shelve ?: return@updateState state
      state.copy(overLimit = state.overLimit.copy(proceed = shelve.copy(stopped = true)))
    }
  }

  /**
   * Closes the grid back to where it was opened from when videos were added to a tape that exists.
   * A new tape whose copies were [stopped] is not played either, since playing would ask for the
   * copies that were just stopped.
   */
  fun finishedWith(
    tape: TapeId,
    stopped: Boolean = false,
  ) = emit(
    when {
      state.value.target != null -> Event.Leave
      stopped -> Event.Shelved(tape)
      else -> Event.Taped(tape)
    },
  )

  private fun finish(
    tape: TapeId,
    stopped: Boolean = false,
  ) {
    run = 0
    updateState { it.copy(taping = null, sleeve = null, card = null, picked = emptyList(), inCloud = emptySet()) }
    finishedWith(tape, stopped)
  }

  private fun stopTaping(event: Event) {
    run = 0
    updateState { it.copy(taping = null, sleeve = null, card = null) }
    end(event)
  }
}

private val TapingProgress.count: TapingCount
  get() = tapingCount(added.total, added.held, mine, added.unreadable, others)
