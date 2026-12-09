package com.pocketvcr.feature.library.ui.grid

import androidx.compose.ui.graphics.ImageBitmap
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.ShelfNotices
import com.pocketvcr.core.domain.tape.add.PickedTaping
import com.pocketvcr.core.domain.tape.add.TapingOutcome
import com.pocketvcr.core.domain.tape.add.TapingProgress
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.library.DeviceVideo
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
  private fun end(event: Event) {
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
      val end =
        taping.run(
          videos,
          onto,
          onProgress = { progress ->
            updateState { if (it.taping == null || mine != run) it else it.copy(taping = progress.count) }
          },
          label = label,
        )
      // A run that was released, or that another add has followed, leaves the card to that add.
      if (mine != run) return@launch
      when (end) {
        is TapingOutcome.Taped -> {
          finish(end.tape)
        }
        TapingOutcome.AllFailed -> {
          stopTaping(Event.AllFailed)
        }
        TapingOutcome.Cancelled -> {
          stopTaping(Event.Cancelled)
        }
        // What was added stays on the tape, so it is shelved as it is, and a second tap cannot make it again.
        is TapingOutcome.Stopped -> {
          finish(end.tape, stopped = true)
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
   * Closes the grid back to where it was opened from when videos were added to a tape that exists.
   * A new tape whose copies were [stopped] is not played either, since playing would ask for the
   * copies that were just stopped.
   */
  private fun finishedWith(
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
