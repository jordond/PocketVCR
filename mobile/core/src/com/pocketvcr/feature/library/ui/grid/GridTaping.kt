package com.pocketvcr.feature.library.ui.grid

import androidx.compose.ui.graphics.ImageBitmap
import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.tape.AddPickedOutcome
import com.pocketvcr.core.domain.tape.PickedTaping
import com.pocketvcr.core.domain.tape.ShelfNotice
import com.pocketvcr.core.domain.tape.ShelfNotices
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapingEnd
import com.pocketvcr.core.domain.tape.TapingProgress
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.State
import com.pocketvcr.ui.components.taping.TapingCount
import com.pocketvcr.ui.components.taping.tapingCount
import com.pocketvcr.ui.components.taping.tapingStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private val Log = Logger.withTag("GridTaping")

/**
 * The taping of several videos as the grid's Model shows it: the run whose card is up, and how each
 * run ends in the Model's state and events. The adding itself is [PickedTaping]'s.
 */
internal class GridTaping(
  private val taping: PickedTaping,
  private val notices: ShelfNotices,
  private val scope: CoroutineScope,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
  private val emit: (Event) -> Unit,
  /** The picture of a video the grid lists, as its cell shows it. */
  private val pictureOf: suspend (DeviceVideo) -> ImageBitmap?,
  /** The label picture of a tape. */
  private val labelOf: suspend (Tape) -> ImageBitmap?,
) {
  /** The shelf opened this grid to tape the videos its picker brought. */
  var openedForBrowsed = false

  private var runs = 0

  /** The add whose card is up, or 0. */
  private var run = 0

  /** What the taping card needs to be drawn again when its screen is made anew, as it is by a rotation on Android. */
  var card: TapingCard? = null
    private set

  fun begun(card: TapingCard) {
    this.card = card
  }

  /** Cancel on the taping card, the one Cancel that puts the tape back as it was. */
  fun cancel() = taping.cancel()

  /** The work goes on without the card, and the tape is on the shelf already. */
  fun keepBrowsing() {
    taping.release()
    run = 0
    card = null
    updateState {
      it.copy(
        taping = null,
        sleeve = null,
        picked = emptyList(),
        inCloud = emptySet(),
        selecting = it.target != null,
      )
    }
    if (state.value.target != null) emit(Event.Leave) else leaveIfRefused()
  }

  /**
   * A grid the shelf opened for what its picker brought, where the library cannot be listed, was
   * never looked at for itself. When that taping ends with no tape to show it closes back to the
   * shelf, as the picker would have on its own. A grid the user opened stays, also when it cannot
   * list the library, and so does one where another taping is up.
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
   * Says how an add ended without a tape, and leaves a grid that has nothing else to show. That
   * none could be played is then the shelf's to say, since what this screen says goes with it.
   */
  fun end(event: Event) {
    if (!leavesRefused) {
      emit(event)
      return
    }
    if (event == Event.AllFailed) notices.post(ShelfNotice.NoneCouldBePlayed) else emit(event)
    emit(Event.Leave)
  }

  fun start(
    videos: List<VideoRef>,
    onto: Tape?,
  ) {
    val first = if (onto == null) state.value.videos.firstOrNull { it.video == videos.firstOrNull() } else null
    updateState {
      it.copy(taping = tapingStart(total = videos.size, held = onto?.parts?.size ?: 0), sleeve = TapingSleeve(first))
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
        )
      // A run that was released, or that another add has followed, only closes what it opened.
      val current = mine == run
      when (end) {
        is TapingEnd.Taped -> {
          if (!leftOffShown && current) finish(end.tape)
        }
        TapingEnd.AllFailed -> {
          if (leftOffShown) {
            lose(current)
          } else if (current) {
            stopTaping(Event.AllFailed)
          }
        }
        TapingEnd.Cancelled -> {
          if (current) stopTaping(Event.Cancelled)
        }
        // What was added stays on the tape, so it is shelved as it is, and a second tap cannot make it again.
        is TapingEnd.Stopped -> {
          if (leftOffShown) {
            stop(current)
          } else if (current) {
            finish(end.tape, stopped = true)
          }
        }
        TapingEnd.ShelfFull -> {
          if (current) stopTaping(Event.OpenGate(Gate.Shelf))
        }
        is TapingEnd.LeftOff -> {
          leaveOff(mine, end.added)
        }
        TapingEnd.Released -> {
          Unit
        }
      }
    }
  }

  /** Reads the sleeve's picture for the run [mine], and gives it to the card when that is still up. */
  private suspend fun picture(
    mine: Int,
    first: DeviceVideo?,
    onto: Tape?,
  ) {
    val picture =
      nullOnFailure(Log, "Could not read the taping card's picture") {
        if (onto != null) labelOf(onto) else first?.let { pictureOf(it) }
      } ?: return
    updateState { if (mine == run && it.sleeve != null) it.copy(sleeve = it.sleeve.copy(picture = picture)) else it }
  }

  /**
   * The taping stops for the dialog, and what was added goes on being made ready behind it. The
   * tape is shelved when the dialog is closed, unless every copy failed meanwhile ([lose]), or the
   * card was taken away, when the dialog only closes.
   */
  private fun leaveOff(
    mine: Int,
    added: AddPickedOutcome.Started,
  ) {
    val current = mine == run
    val limits = state.value.limits.copy(picked = 0, onTape = added.held + added.total)
    val proceed = if (added.total == 0 || !current) Proceed.Nothing else Proceed.Shelve(added.tape)
    val dialog = leftOffDialog(limits, added.total, added.leftOff, proceed, endsTaping = current)
    if (current) card = null
    updateState {
      it.copy(
        taping = if (current) null else it.taping,
        sleeve = if (current) null else it.sleeve,
        overLimit = dialog,
      )
    }
  }

  /**
   * The tape is gone, as it is when no video could be made ready, so there is nothing to shelve.
   * The dialog says so when it is closed; once it has been, or when it was another run's, the
   * shelf is left the word, since nothing on this screen will say it.
   */
  private fun lose(current: Boolean) {
    if (current && state.value.overLimit != null) {
      updateState { it.copy(overLimit = it.overLimit?.copy(proceed = Proceed.Lost)) }
    } else {
      notices.post(ShelfNotice.NoneCouldBePlayed)
    }
  }

  /** The copies were stopped while the dialog is up, so the tape it shelves when it is closed is not played. */
  private fun stop(current: Boolean) {
    if (!current) return
    updateState { state ->
      val shelve = state.overLimit?.proceed as? Proceed.Shelve ?: return@updateState state
      state.copy(overLimit = state.overLimit.copy(proceed = shelve.copy(stopped = true)))
    }
  }

  /**
   * A tape that exists is not played when videos are added to it: the grid closes back to where it
   * was opened from. A new tape whose copies were [stopped] is not played either, since playing it
   * would ask for the copies that were just stopped: it is left on the shelf as it is.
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
    card = null
    updateState { it.copy(taping = null, sleeve = null, picked = emptyList(), inCloud = emptySet()) }
    finishedWith(tape, stopped)
  }

  private fun stopTaping(event: Event) {
    run = 0
    card = null
    updateState { it.copy(taping = null, sleeve = null) }
    end(event)
  }
}

private val TapingProgress.count: TapingCount
  get() = tapingCount(added.total, added.held, mine, added.unreadable, others)
