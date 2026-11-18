package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.canAdd
import com.pocketvcr.core.domain.membership.mostAfterUndo
import com.pocketvcr.core.domain.tape.FitParts
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartRestore
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.RemovedPart
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.labelOutdated
import com.pocketvcr.core.domain.tape.playable
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.domain.tape.unmadeOn
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.media.PartPictures
import com.pocketvcr.core.platform.media.labelMoment
import com.pocketvcr.feature.library.ui.TapeSummary
import com.pocketvcr.feature.library.ui.UndoOffers
import com.pocketvcr.feature.library.ui.failedByTape
import com.pocketvcr.feature.library.ui.readyParts
import com.pocketvcr.feature.library.ui.summary
import com.pocketvcr.ui.kit.snackbar.SnackbarDuration
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** How long the offer to make the label again stays, from the last change that renewed it: as long as a long message. */
internal val LabelOfferTime = SnackbarDuration.Long.millis.milliseconds

/**
 * What is on a tape, seen from the shelf: its videos can be reordered, taken off, added to
 * and trimmed, and a failure to add one is seen here and dismissed. A change of order and a
 * video taken off can each be undone, which the screen offers for as long as [State.offers] has
 * them.
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class TapeContentsModel(
  private val repository: TapeRepository,
  private val access: VideoAccess,
  private val fit: FitParts,
  private val prepare: PrepareParts,
  private val pictures: PartPictures,
  private val membership: MembershipRepository,
  private val labels: TapeLabels,
  private val appScope: CoroutineScope,
) : UiStateViewModel<TapeContentsModel.State, TapeContentsModel.Event>(State(standing = membership.standing.value)) {
  private var opened = false
  private var settling: Job? = null
  private val drawn = mutableMapOf<PartId, PictureKey>()
  private val drawing = mutableMapOf<PartId, Job>()

  /** The videos whose probe has been made, so a change to the tape does not probe them again. */
  private var probedBefore = emptySet<PartId>()

  private val offers = UndoOffers<RemovedPart>(appScope) { repository.discardPart(it) }

  /** How long each offer has left. They run here and not on the screen, which a rotation makes anew. */
  private var movesClock: Job? = null
  private var takenOffClock: Job? = null
  private var labelClock: Job? = null

  /** The first video, and its start, as this screen last saw it, so that a change to either is offered once. */
  private var seenFirst: Pair<PartId, Duration?>? = null

  init {
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
    viewModelScope.launch {
      repository.tapes
        .map { tapes -> tapes.sumOf { it.parts.size } }
        .collect { videos -> updateState { it.copy(videosOnShelf = videos) } }
    }
    viewModelScope.launch {
      prepare.parts.collect { parts -> updateState { it.copy(preparing = parts).withRows() } }
    }
  }

  /** Starts on the tape [id]. Only the first call has an effect. */
  fun open(id: TapeId) {
    if (opened) return
    opened = true
    viewModelScope.launch {
      repository.tape(id).collect { tape ->
        if (tape == null) {
          emit(Event.Left)
          return@collect
        }
        updateState { it.copy(phase = Phase.Loaded, tape = tape).withRows() }
        settle(tape)
        draw(tape)
      }
    }
  }

  /** The videos may have gone, or been allowed again, or changed, since this was last looked at. */
  fun refresh() {
    probedBefore = emptySet()
    state.value.tape?.let(::settle)
  }

  /** Which videos are gone, and how long each of the others is now, since a stored trim is fitted to that. */
  private fun settle(tape: Tape) {
    settling?.cancel()
    settling =
      viewModelScope.launch {
        val gone = access.missing(tape.parts.map { it.video }).let { lost -> tape.parts.filter { it.video in lost } }
        val goneIds = gone.mapTo(mutableSetOf()) { it.id }
        val outside =
          if (access.libraryLimited()) {
            gone.filter { access.mayBeOutsideSelection(it.video) }.mapTo(mutableSetOf()) { it.id }
          } else {
            emptySet()
          }
        updateState { it.copy(gone = goneIds, outside = outside).withRows() }
        offerLabel(tape, firstGone = tape.parts.first().id in goneIds)
        val toProbe = tape.parts.filter { it.ready && it.id !in goneIds && it.id !in probedBefore }
        if (toProbe.isEmpty()) return@launch
        val found = fit(tape.copy(parts = toProbe), goneIds)
        probedBefore += toProbe.map { it.id }
        val here = tape.parts.mapTo(mutableSetOf()) { it.id }
        updateState { it.copy(probed = (it.probed + found).filterKeys { id -> id in here }).withRows() }
      }
  }

  /**
   * Makes the picture of each video again when it is a different one: when the moment it is taken
   * at moves, which a trim of either end does, and when its copy is ready, which a picture made before it may have lacked. A picture
   * that cannot be made leaves the video blank, except that the old one is not kept for another frame.
   */
  private fun draw(tape: Tape) {
    val here = tape.parts.mapTo(mutableSetOf()) { it.id }
    (drawn.keys - here).forEach { gone ->
      drawn.remove(gone)
      drawing.remove(gone)?.cancel()
    }
    updateState { state -> state.copy(pictures = state.pictures.filterKeys { it in here }) }
    tape.parts.forEach { part ->
      val key = PictureKey(part.labelMoment, part.ready)
      val before = drawn.put(part.id, key)
      if (before == key) return@forEach
      val framed = before?.moment == key.moment
      drawing.remove(part.id)?.cancel()
      drawing[part.id] =
        viewModelScope.launch {
          val picture = pictures.picture(part)
          updateState { state ->
            when {
              picture != null -> state.copy(pictures = state.pictures + (part.id to picture))
              framed -> state
              else -> state.copy(pictures = state.pictures - part.id)
            }
          }
        }
    }
  }

  private data class PictureKey(
    val moment: Duration,
    val ready: Boolean,
  )

  /**
   * Puts [part] at place [to] in the order, which is what a drag by [to] places does and what Up
   * and Down do for one. It takes effect at once and the screen offers to undo it.
   */
  fun move(
    part: PartId,
    to: Int,
  ) {
    val tape = state.value.tape ?: return
    val order = tape.parts.map { it.id }
    val from = order.indexOf(part)
    if (from < 0 || to !in order.indices || from == to) return
    val next = order.toMutableList().apply { add(to, removeAt(from)) }
    viewModelScope.launch {
      val previous = repository.moveParts(tape.id, next)
      if (previous == next) return@launch
      updateState { it.copy(offers = it.offers.copy(moved = it.offers.moved ?: previous)) }
      movesClock = movesClock.restarted(TapeLimits.UndoWindow, ::closeMoves)
    }
  }

  /**
   * Puts the tape back in the order it had before the moves on offer, less the videos taken off
   * since and with the ones added since at the end.
   */
  fun undoMove() {
    val previous = state.value.offers.moved ?: return
    closeMoves()
    val tape = state.value.tape ?: return
    val order = previous.reconciled(tape.parts.map { it.id })
    viewModelScope.launch { repository.moveParts(tape.id, order) }
  }

  /** The offer to undo the moves ended, so the next move starts a new one. */
  private fun closeMoves() {
    movesClock?.cancel()
    updateState { it.copy(offers = it.offers.copy(moved = null)) }
  }

  /**
   * The last video of a tape cannot be taken off: the tape is removed from the shelf. A
   * video whose copy could not be made takes its failure with it, so no row is left to say it.
   */
  fun takeOff(part: PartId) {
    val tape = state.value.tape ?: return
    if (tape.parts.size < 2) return
    val failed = state.value.preparing.any { it.part == part && it.progress is PrepareProgress.Failed }
    viewModelScope.launch {
      val removed = repository.removePart(tape.id, part) ?: return@launch
      if (failed) prepare.dismiss(part)
      offers.offer(removed)
      updateState { it.copy(offers = it.offers.copy(takenOff = it.offers.takenOff + removed)) }
      takenOffClock = takenOffClock.restarted(TapeLimits.UndoWindow, ::discard)
    }
  }

  /**
   * Puts the videos taken off back with their trims, the newest first so that each goes to the
   * place it came from, and says why when one cannot be. A tape that is not on the shelf any
   * more is left, and nothing is said. A video that came back without its copy is made ready again.
   */
  fun putBack() {
    val open = endTakenOff()
    if (open.isEmpty()) return
    viewModelScope.launch {
      val reasons = mutableMapOf<Event.NotPutBack.Reason, Int>()
      val most = state.value.standing.mostAfterUndo(heldBefore = open.maxOf { it.videosOnShelf })
      open.asReversed().forEach { part ->
        val reason =
          when (repository.restorePart(part, most)) {
            PartRestore.Restored -> {
              if (!part.part.ready) prepare.retry(part.part.id)
              return@forEach
            }
            PartRestore.TapeGone -> {
              null
            }
            PartRestore.AlreadyOnTape -> {
              Event.NotPutBack.Reason.AlreadyBack
            }
            PartRestore.TapeFull -> {
              Event.NotPutBack.Reason.TapeFull
            }
            PartRestore.ShelfFull -> {
              Event.NotPutBack.Reason.ShelfFull
            }
          }
        repository.discardPart(part)
        reason?.let { reasons[it] = (reasons[it] ?: 0) + 1 }
      }
      reasons.forEach { (reason, count) -> emit(Event.NotPutBack(reason, count)) }
    }
  }

  /** The offer to put the videos back ran its time, so they cannot come back. */
  private fun discard() {
    val open = endTakenOff()
    viewModelScope.launch { open.forEach { repository.discardPart(it) } }
  }

  /** Ends the offer for the videos taken off, and gives the ones that were still on it. */
  private fun endTakenOff(): List<RemovedPart> {
    takenOffClock?.cancel()
    val open =
      state.value.offers.takenOff
        .filter { offers.end(it) }
    updateState { it.copy(offers = it.offers.copy(takenOff = emptyList())) }
    return open
  }

  /**
   * The screen is left for good, which is the end of every offer that is still open. A screen that
   * is only made anew, as by a rotation, keeps them: they are in the state.
   */
  override fun onCleared() {
    offers.closeAll()
  }

  private fun Job?.restarted(
    after: Duration,
    lapse: () -> Unit,
  ): Job {
    this?.cancel()
    return viewModelScope.launch {
      delay(after)
      lapse()
    }
  }

  /** The user has seen that [part] could not be added. */
  fun dismiss(part: PartId) {
    prepare.dismiss(part)
  }

  /** "Try again" on a video that is on the tape and whose copy could not be made, or was stopped. */
  fun retry(part: PartId) {
    prepare.retry(part)
  }

  /** "Add videos". A guest whose shelf has no room is told how to keep more instead. */
  fun addVideos() {
    val current = state.value
    val tape = current.tape ?: return
    when (current.note) {
      is Note.TapeFull -> Unit
      is Note.GuestFull, is Note.OverLimit -> emit(Event.OpenGate(Gate.Shelf))
      null -> emit(Event.AddVideos(tape.id))
    }
  }

  /**
   * Offers to make the label's picture again when it is outdated and the first video, or its
   * start, is not the one this screen last saw. That is one offer, which a further change renews
   * and does not add to, and one when the list opens on a label that is already outdated. It goes
   * when the label is right again. A first video that is gone has no picture to take.
   */
  private fun offerLabel(
    tape: Tape,
    firstGone: Boolean,
  ) {
    val first = tape.parts.first()
    val key = first.id to first.from
    val changed = key != seenFirst
    seenFirst = key
    if (!tape.labelOutdated || firstGone) {
      closeLabel()
    } else if (changed) {
      val offer = if (tape.labelSource?.part == first.id) LabelOffer.OldStart else LabelOffer.OldFirst
      updateState { it.copy(offers = it.offers.copy(label = offer)) }
      labelClock = labelClock.restarted(LabelOfferTime, ::closeLabel)
    }
  }

  private fun closeLabel() {
    labelClock?.cancel()
    updateState { it.copy(offers = it.offers.copy(label = null)) }
  }

  /** "Update label": makes the picture again from the first video, which is what the offer was for. */
  fun updateLabel() {
    closeLabel()
    val tape = state.value.tape ?: return
    viewModelScope.launch { if (labels.update(tape.id) == null) emit(Event.LabelNotUpdated) }
  }

  internal enum class Phase { Loading, Loaded }

  /** What the line above "Add videos" says, and what the button does about it. */
  @Immutable
  internal sealed interface Note {
    data class TapeFull(
      val most: Int,
    ) : Note

    data class GuestFull(
      val videos: Int,
      val limit: Int,
    ) : Note

    data class OverLimit(
      val videos: Int,
      val limit: Int,
    ) : Note
  }

  /** What the band over the rows says beside the count. */
  @Immutable
  internal sealed interface BandEnd {
    data class Length(
      val running: Duration,
    ) : BandEnd

    data class Ready(
      val ready: Int,
      val of: Int,
    ) : BandEnd

    data object AllMissing : BandEnd
  }

  @Immutable
  internal data class State(
    val phase: Phase = Phase.Loading,
    val tape: Tape? = null,
    val gone: Set<PartId> = emptySet(),
    val outside: Set<PartId> = emptySet(),
    val probed: Map<PartId, Duration> = emptyMap(),
    val preparing: List<PreparingPart> = emptyList(),
    val rows: List<ContentsEntry> = emptyList(),
    val pictures: Map<PartId, ImageBitmap> = emptyMap(),
    val standing: Standing = Standing(),
    /** Every video on every tape, which is what a guest's shelf counts. */
    val videosOnShelf: Int = 0,
    /** What the screen's messages offer, for as long as each is here. */
    val offers: ContentsOffers = ContentsOffers(),
  ) {
    val videos: Int
      get() = tape?.parts?.size ?: 0

    /** What the tape's sleeve says about its videos. */
    val summary: TapeSummary?
      get() =
        tape?.summary(
          gone,
          unmade = preparing.unmadeOn(tape.id),
          failed = preparing.failedByTape()[tape.id].orEmpty(),
        )

    /** Every video of the tape is gone, so it cannot play. */
    val allGone: Boolean
      get() = tape != null && tape.parts.all { it.id in gone }

    val band: BandEnd
      get() {
        val tape = tape ?: return BandEnd.Length(Duration.ZERO)
        return when {
          allGone -> BandEnd.AllMissing
          // A tape of one says its length whatever its copy is doing, as its sleeve does: a whole
          // video plays without one, so "0 of 1 ready" would say it cannot.
          tape.parts.size > 1 &&
            rows.any {
              it.kind == RowKind.Preparing || it.canRetry
            } -> BandEnd.Ready(tape.readyParts(gone, preparing.unmadeOn(tape.id)), tape.parts.size)
          else -> BandEnd.Length(tape.playable(gone).runtime())
        }
      }

    /** The line that says why videos cannot be added, in the order that matters. A shelf over its limit keeps its videos. */
    val note: Note?
      get() =
        when {
          videos >= TapeLimits.MostVideos -> Note.TapeFull(TapeLimits.MostVideos)
          standing.canAdd(videosOnShelf, adding = 1) -> null
          videosOnShelf > GuestLimits.ShelfVideos -> Note.OverLimit(videosOnShelf, GuestLimits.ShelfVideos)
          else -> Note.GuestFull(videosOnShelf, GuestLimits.ShelfVideos)
        }

    fun withRows(): State =
      if (tape == null) this else copy(rows = contentsRows(tape, gone, outside, probed, preparing))
  }

  internal sealed interface Event {
    /** The video that was taken off could not be put back, for [reason]. */
    data class NotPutBack(
      val reason: Reason,
      /** How many of the videos could not be put back for it. */
      val count: Int = 1,
    ) : Event {
      enum class Reason { AlreadyBack, TapeFull, ShelfFull }
    }

    data object LabelNotUpdated : Event

    data class OpenGate(
      val gate: Gate,
    ) : Event

    data class AddVideos(
      val tape: TapeId,
    ) : Event

    /** The tape is not on the shelf any more. */
    data object Left : Event
  }
}
