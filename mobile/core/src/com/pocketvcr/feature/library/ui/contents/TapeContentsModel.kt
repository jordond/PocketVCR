package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.ReplaceVideo
import com.pocketvcr.core.domain.tape.add.PartRemovals
import com.pocketvcr.core.domain.tape.play.FitParts
import com.pocketvcr.core.domain.tape.play.TapeAvailability
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.domain.trim.TrimOpening
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.TapeEdit
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PartRestoreOutcome
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.ReplaceVideoOutcome
import com.pocketvcr.core.model.tape.ReplacedVideo
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.asLabelOrigin
import com.pocketvcr.core.model.tape.labelOutdated
import com.pocketvcr.core.model.tape.playable
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.prepare.unmadeOn
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.trim.TrimOpeningOutcome
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.pictures.PartPictures
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarDuration
import com.pocketvcr.feature.library.ui.common.TapeSummary
import com.pocketvcr.feature.library.ui.common.failedByTape
import com.pocketvcr.feature.library.ui.common.readyParts
import com.pocketvcr.feature.library.ui.common.summary
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.contents.contentsRows
import com.pocketvcr.ui.contents.reconciled
import com.pocketvcr.ui.trim.CloseUpFrames
import com.pocketvcr.ui.trim.TrimDraft
import com.pocketvcr.ui.trim.TrimTab
import com.pocketvcr.ui.trim.keptOn
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val Log = Logger.withTag("TapeContentsModel")

// Sharp enough for the still above the strip, and small enough to read while an end is dragged.
private const val TrimFramePx = 480

// Read while the tape slides under the head, so it is no taller than the trim's.
private const val StillFramePx = 480

/**
 * Lasts as long as a long message, counted from the last change that renewed the offer.
 */
internal val LabelOfferTime = SnackbarDuration.Long.millis.milliseconds

/**
 * A change of order, a kept trim and a video taken off take effect at once. The screen offers Undo for each for
 * as long as [State.offers] has it. A turn takes effect at once too, and is undone by turning on.
 */
@AssistedInject
internal class TapeContentsModel(
  @Assisted private val id: TapeId,
  private val repository: TapeRepository,
  private val availability: TapeAvailability,
  private val fit: FitParts,
  private val prepare: PrepareParts,
  pictures: PartPictures,
  private val labels: TapeLabels,
  private val removals: PartRemovals,
  private val analytics: Analytics,
  private val opening: TrimOpening,
  private val players: TapePlayerFactory,
  private val replaceVideo: ReplaceVideo,
) : UiStateViewModel<TapeContentsModel.State, TapeContentsModel.Event>(State()) {
  private var settling: Job? = null
  private val partPictures = PartPictureCache(pictures, viewModelScope)

  private var probedBefore = emptySet<PartId>()

  // The offers' clocks run here and not on the screen, which a rotation makes anew.
  private var movesClock: Job? = null
  private var takenOffClock: Job? = null
  private var labelClock: Job? = null

  private var trimmedClock: Job? = null

  private var foundClock: Job? = null

  // Made for the first trim, to read the pictures the lane's ends show.
  private var player: TapePlayer? = null
  private var frames: CloseUpFrames? = null
  private var trimOpening: Job? = null
  private var trimPart: TapePart? = null

  // The video whose copy the player holds, and how it was turned when loaded, so a look through one video loads
  // its copy once.
  private var loaded: PartId? = null
  private var loadedTurn = PictureTurn.None
  private var lookWanted: Pair<PartId, Duration>? = null
  private var lookedAt: Pair<PartId, Duration>? = null
  private var looking: Job? = null

  // A picture's changes are written one at a time, each from what was stored before it.
  private val turning = Mutex()

  // The first video, its start and its turn as last seen, so a change to any is offered once.
  private var seenFirst: Triple<PartId, Duration?, PictureTurn>? = null

  init {
    viewModelScope.launch {
      prepare.parts.collect { parts -> updateState { it.copy(preparing = parts).withRows() } }
    }
    partPictures.pictures.mergeState { state, pictures -> state.copy(pictures = pictures) }
    viewModelScope.launch {
      repository.tape(id).collect { tape ->
        if (tape == null) {
          emit(Event.Left)
          return@collect
        }
        updateState { it.copy(phase = Phase.Loaded, tape = tape).withRows() }
        state.value.trim?.let { lane -> if (tape.parts.none { it.id == lane.part }) leaveTrim() }
        settle(tape)
        partPictures.show(tape)
        lookAgain(tape)
      }
    }
  }

  fun refresh() {
    probedBefore = emptySet()
    state.value.tape?.let(::settle)
  }

  private fun settle(tape: Tape) {
    settling?.cancel()
    settling =
      viewModelScope.launchReporting(Log, "Could not read which videos of the tape are gone") {
        val loss = availability.lost(tape)
        val goneIds = loss.gone
        updateState { it.copy(gone = goneIds, outside = loss.outside, copyOnly = loss.copyOnly).withRows() }
        offerLabel(tape, firstGone = tape.parts.first().id in goneIds)
        // A video held only as a copy has nothing to probe: it keeps its stored length, which its copy was held to.
        val toProbe =
          tape.parts.filter {
            it.ready && it.id !in goneIds && it.id !in loss.copyOnly && it.id !in probedBefore
          }
        if (toProbe.isEmpty()) return@launchReporting
        val found = fit(tape.copy(parts = toProbe), goneIds)
        probedBefore += toProbe.map { it.id }
        val here = tape.parts.mapTo(mutableSetOf()) { it.id }
        updateState { it.copy(probed = (it.probed + found).filterKeys { id -> id in here }).withRows() }
      }
  }

  fun move(
    part: PartId,
    to: Int,
  ) {
    val tape = state.value.tape ?: return
    val order = tape.parts.map { it.id }
    val from = order.indexOf(part)
    if (from < 0 || to !in order.indices || from == to) return
    val next = order.toMutableList().apply { add(to, removeAt(from)) }
    viewModelScope.launchReporting(Log, "Could not move a video on the tape", onFailure = ::sayFailed) {
      val previous = repository.moveParts(tape.id, next)
      if (previous == next) return@launchReporting
      analytics.track(AnalyticsEvent.TapeEdited(TapeEdit.VideosReordered))
      updateState { it.copy(offers = it.offers.copy(moved = it.offers.moved ?: previous)) }
      movesClock = movesClock.restarted(TapeLimits.UndoWindow, ::closeMoves)
    }
  }

  /**
   * Puts the tape back in the order it had before the moves on offer, less the videos taken off
   * since and with the ones added since at the end. An order that cannot be written leaves the
   * offer up again, for a whole window.
   */
  fun undoMove() {
    val previous = state.value.offers.moved ?: return
    closeMoves()
    val tape = state.value.tape ?: return
    val order = previous.reconciled(tape.parts.map { it.id })
    val failed = {
      updateState { it.copy(offers = it.offers.copy(moved = it.offers.moved ?: previous, again = it.offers.again + 1)) }
      movesClock = movesClock.restarted(TapeLimits.UndoWindow, ::closeMoves)
      sayFailed()
    }
    viewModelScope.launchReporting(Log, "Could not put the tape back in its order", onFailure = failed) {
      repository.moveParts(tape.id, order)
    }
  }

  private fun closeMoves() {
    movesClock?.cancel()
    updateState { it.copy(offers = it.offers.copy(moved = null)) }
  }

  /**
   * Opens the lane on [part] once it is known to be trimmable and its copy is loaded. A video that cannot be trimmed
   * here opens the trim screen, which says why.
   */
  fun trim(part: PartId) {
    val tape = state.value.tape ?: return
    if (trimOpening?.isActive == true || state.value.trim != null) return
    lookWanted = null
    looking?.cancel()
    // A load that was stopped may have left either copy in the player.
    loaded = null
    trimOpening =
      viewModelScope.launchReporting(Log, "Could not open the trim", onFailure = ::sayFailed) {
        val opened = opening.open(tape.id, part) {}
        if (opened !is TrimOpeningOutcome.Loaded) {
          emit(Event.FineTrim(tape.id, part))
          return@launchReporting
        }
        val draft = TrimDraft.of(opened.fitted.from, opened.fitted.to, opened.length)
        trimPart = opened.fitted
        // The lane's first picture lets the still's go, so the still is dropped before it is closed.
        updateState { it.copy(trim = TrimLane(part, draft, baseline = draft), still = null) }
        // The lane works without its pictures: the block's own picture stays up.
        if (trimPlayer().loadClip(opened.copy, turn = opened.fitted.turn) == null) {
          loaded = part
          loadedTurn = opened.fitted.turn
          follow()
        }
      }
  }

  private fun trimPlayer(): TapePlayer =
    player ?: players.create(viewModelScope).also { made ->
      player = made
      frames =
        CloseUpFrames(made, viewModelScope) { shown ->
          // No picture is one let go: the last one stays up until the next is ready.
          val image = shown.lastOrNull()?.image
          updateState { state ->
            if (state.trim != null) {
              state.copy(trim = state.trim.copy(frame = image))
            } else {
              state.copy(still = image?.let { picture -> loaded?.let { TapeStill(it, picture) } })
            }
          }
        }
    }

  /**
   * Reads the picture of [part] at [into] its kept length, for the still above the strip. Only the newest place asked
   * for waits while a picture is read. A video with no copy held keeps its stored picture, and so does every video
   * while a trim is open.
   */
  fun look(
    part: PartId,
    into: Duration,
  ) {
    if (state.value.trim != null || trimOpening?.isActive == true) return
    lookedAt = part to into
    lookWanted = part to into
    if (looking?.isActive == true) return
    looking =
      viewModelScope.launchReporting(Log, "Could not read the picture at the playhead") {
        while (true) {
          val (id, at) = lookWanted ?: break
          lookWanted = null
          val stored =
            state.value.tape
              ?.parts
              ?.firstOrNull { it.id == id } ?: continue
          if (loaded != id || loadedTurn != stored.turn) {
            val held = prepare.held(stored) ?: continue
            val made = trimPlayer()
            frames?.clear()
            loaded = null
            if (made.loadClip(held.file, turn = stored.turn) != null) continue
            loaded = id
            loadedTurn = stored.turn
          }
          frames?.follow((stored.from ?: Duration.ZERO) + at, StillFramePx)
        }
      }
  }

  // The still of a video turned since it was loaded is read again, turned.
  private fun lookAgain(tape: Tape) {
    val (part, into) = lookedAt ?: return
    val turn = tape.parts.firstOrNull { it.id == part }?.turn ?: return
    if (loaded == part && turn != loadedTurn) look(part, into)
  }

  fun turn(part: PartId) = changeTurn(part, PictureTurn::turned)

  fun flip(part: PartId) = changeTurn(part, PictureTurn::flipped)

  fun zoom(
    part: PartId,
    cut: PictureCut,
  ) = changePicture(part) { id, stored ->
    if (cut != PictureCut.of(stored)) repository.setZoom(id, part, cut.zoom, cut.at, cut.across)
  }

  fun resetPicture(part: PartId) =
    changePicture(part) { id, stored ->
      if (stored.turn != PictureTurn.None) repository.setTurn(id, part, PictureTurn.None)
      val whole = PictureCut()
      if (PictureCut.of(stored) != whole) repository.setZoom(id, part, whole.zoom, whole.at, whole.across)
    }

  private fun changeTurn(
    part: PartId,
    change: (PictureTurn) -> PictureTurn,
  ) = changePicture(part) { id, stored ->
    val next = change(stored.turn)
    if (next != stored.turn) repository.setTurn(id, part, next)
  }

  private fun changePicture(
    part: PartId,
    change: suspend (TapeId, TapePart) -> Unit,
  ) {
    val id = state.value.tape?.id ?: return
    viewModelScope.launchReporting(Log, "Could not change a video's picture", onFailure = ::sayFailed) {
      turning.withLock {
        val stored =
          repository
            .tape(id)
            .first()
            ?.parts
            ?.firstOrNull { it.id == part } ?: return@withLock
        change(id, stored)
      }
    }
  }

  private fun follow() {
    val lane = state.value.trim ?: return
    frames?.follow(lane.place, TrimFramePx)
  }

  fun moveTrim(
    tab: TrimTab,
    at: Duration,
  ) {
    val lane = state.value.trim ?: return
    val moved = if (tab == TrimTab.Start) lane.draft.withStart(at) else lane.draft.withEnd(at)
    updateState { it.copy(trim = lane.copy(draft = moved.draft, held = tab)) }
    follow()
  }

  fun resetTrim() {
    val lane = state.value.trim ?: return
    updateState { it.copy(trim = lane.copy(draft = lane.baseline)) }
    follow()
  }

  fun leaveTrim() {
    trimOpening?.cancel()
    if (state.value.trim == null) return
    frames?.clear()
    trimPart = null
    updateState { it.copy(trim = null) }
  }

  /**
   * Stores the lane's trim and offers Undo for it. [thenFine] opens the trim screen on the video after.
   */
  fun keepTrim(thenFine: Boolean = false) {
    val lane = state.value.trim ?: return
    val tape = state.value.tape ?: return
    val fitted = trimPart ?: return
    leaveTrim()
    viewModelScope.launchReporting(Log, "Could not keep the trim", onFailure = ::sayFailed) {
      val kept = lane.draft.keptOn(fitted)
      if (kept != null && lane.changed) {
        val before = tape.parts.firstOrNull { it.id == lane.part }
        repository.setTrim(tape.id, lane.part, kept.part.from, kept.part.to)
        // Records which end moved, never its new position.
        analytics.track(AnalyticsEvent.TrimSaved(startMoved = kept.startMoved, endMoved = kept.endMoved))
        if (before != null) offerTrimmed(TrimmedPart(lane.part, before.from, before.to))
      }
      if (thenFine) emit(Event.FineTrim(tape.id, lane.part))
    }
  }

  private fun offerTrimmed(before: TrimmedPart) {
    updateState {
      val first = it.offers.trimmed?.takeIf { open -> open.part == before.part } ?: before
      it.copy(offers = it.offers.copy(trimmed = first))
    }
    trimmedClock = trimmedClock.restarted(TapeLimits.UndoWindow, ::closeTrimmed)
  }

  /**
   * Puts back the trim the video had before the trims on offer. A trim that cannot be written leaves the offer up
   * again, for a whole window.
   */
  fun undoTrim() {
    val before = state.value.offers.trimmed ?: return
    closeTrimmed()
    val tape = state.value.tape ?: return
    val failed = {
      updateState {
        it.copy(offers = it.offers.copy(trimmed = it.offers.trimmed ?: before, again = it.offers.again + 1))
      }
      trimmedClock = trimmedClock.restarted(TapeLimits.UndoWindow, ::closeTrimmed)
      sayFailed()
    }
    viewModelScope.launchReporting(Log, "Could not put the trim back", onFailure = failed) {
      repository.setTrim(tape.id, before.part, before.from, before.to)
    }
  }

  private fun closeTrimmed() {
    trimmedClock?.cancel()
    updateState { it.copy(offers = it.offers.copy(trimmed = null)) }
  }

  /**
   * Removes the tape from the shelf when [part] is its last video. A video whose copy could not be
   * made takes its failure with it, so no row is left to say it.
   */
  fun takeOff(part: PartId) {
    val tape = state.value.tape ?: return
    if (tape.parts.size < 2) return
    val copyFailed = state.value.preparing.any { it.part == part && it.progress is PrepareProgress.Failed }
    viewModelScope.launchReporting(Log, "Could not take a video off the tape", onFailure = ::sayFailed) {
      val video = tape.parts.firstOrNull { it.id == part }?.video
      val lastCopy =
        part in state.value.copyOnly && video != null && !repository.holdsElsewhere(video, setOf(part))
      val removed = removals.takeOff(tape.id, part, copyFailed) ?: return@launchReporting
      analytics.track(AnalyticsEvent.TapeEdited(TapeEdit.VideosRemoved))
      updateState {
        val offers = it.offers
        it.copy(
          offers =
            offers.copy(
              takenOff = offers.takenOff + removed,
              lastCopies = offers.lastCopiesStill().let { if (lastCopy) it + part else it - part },
            ),
        )
      }
      takenOffClock = takenOffClock.restarted(TapeLimits.UndoWindow, ::discard)
    }
  }

  /**
   * Says why when a video cannot go back. A write that fails part-way offers the ones that did not
   * go back again, for a whole window.
   */
  fun putBack() {
    val open = endTakenOff()
    if (open.isEmpty()) return
    val failed = {
      val left = removals.onOffer(open)
      if (left.isNotEmpty()) {
        updateState {
          it.copy(offers = it.offers.copy(takenOff = left + it.offers.takenOff, again = it.offers.again + 1))
        }
        takenOffClock = takenOffClock.restarted(TapeLimits.UndoWindow, ::discard)
      }
      sayFailed()
    }
    viewModelScope.launchReporting(Log, "Could not put the videos back on the tape", onFailure = failed) {
      removals.putBack(open).forEach { (restore, count) ->
        if (restore == PartRestoreOutcome.AlreadyOnTape) emit(Event.NotPutBack(count))
      }
    }
  }

  // The offer ran its time: from here the videos cannot come back.
  private fun discard() {
    val open = endTakenOff()
    viewModelScope.launchReporting(Log, "Could not discard the videos taken off") { removals.discard(open) }
  }

  private fun sayFailed() = emit(Event.Failed)

  private fun endTakenOff(): List<RemovedPart> {
    takenOffClock?.cancel()
    val open = state.value.offers.takenOff
    updateState { it.copy(offers = it.offers.copy(takenOff = emptyList())) }
    return open
  }

  /**
   * Ends every open offer, which makes those removals final. A screen only made anew, as by a
   * rotation, keeps them: they are in the state.
   */
  override fun onCleared() {
    removals.closeAll()
    replaceVideo.closeAll()
    frames?.release()
    player?.close()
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

  fun dismiss(part: PartId) {
    prepare.dismiss(part)
  }

  fun retry(part: PartId) {
    prepare.retry(part)
  }

  // The gone video the system picker is open to find.

  /**
   * Opens the picker for a video to put in place of gone video [part].
   */
  fun findVideo(part: PartId) {
    if (part !in state.value.gone) return
    emit(Event.FindVideo(part))
  }

  /**
   * Puts the first of [videos] in place of [part], the one [findVideo] was for. A pick the tape holds already or
   * that cannot be read is refused. Needs no loaded tape, since a pick can come back to a new process.
   */
  fun foundVideo(
    part: PartId,
    videos: List<VideoRef>,
  ) {
    val video = videos.firstOrNull() ?: return
    viewModelScope.launchReporting(Log, "Could not put the found video on the tape", onFailure = ::sayFailed) {
      when (val outcome = replaceVideo(id, part, video)) {
        is ReplaceVideoOutcome.Replaced -> {
          // The new video is read for its kept length once it is ready.
          probedBefore -= part
          offerFound(outcome.replaced)
        }
        ReplaceVideoOutcome.Unreadable, ReplaceVideoOutcome.AlreadyOnTape -> {
          emit(Event.Unreadable)
        }
        ReplaceVideoOutcome.Gone -> {}
      }
    }
  }

  // A newer find ends the offer of the one before.
  private fun offerFound(replaced: ReplacedVideo) {
    discardFound()
    updateState { it.copy(offers = it.offers.copy(found = replaced)) }
    foundClock = foundClock.restarted(TapeLimits.UndoWindow, ::discardFound)
  }

  private fun endFound(): ReplacedVideo? {
    foundClock?.cancel()
    val open = state.value.offers.found
    updateState { it.copy(offers = it.offers.copy(found = null)) }
    return open
  }

  private fun discardFound() {
    val open = endFound() ?: return
    viewModelScope.launchReporting(Log, "Could not discard a replaced video") { replaceVideo.discard(open) }
  }

  /**
   * Puts the gone video back in its place, so another can be picked. A write that fails leaves the offer up again, for
   * a whole window.
   */
  fun undoFound() {
    val replaced = endFound() ?: return
    val failed = {
      updateState { it.copy(offers = it.offers.copy(again = it.offers.again + 1)) }
      offerFound(replaced)
      sayFailed()
    }
    viewModelScope.launchReporting(Log, "Could not undo a found video", onFailure = failed) {
      probedBefore -= replaced.before.id
      if (!replaceVideo.undo(replaced)) sayFailed()
    }
  }

  fun addVideos() {
    val current = state.value
    val tape = current.tape ?: return
    emit(Event.AddVideos(tape.id))
  }

  /**
   * Offers to make the label's picture again when it is outdated and the first video, its start or its
   * turn is not the one last seen, and once when the list opens on an outdated label. A further change
   * renews the one offer. It goes when the label is right again. A gone first video has no picture.
   */
  private fun offerLabel(
    tape: Tape,
    firstGone: Boolean,
  ) {
    val first = tape.parts.first()
    val key = Triple(first.id, first.from, first.turn)
    val changed = key != seenFirst
    seenFirst = key
    if (!tape.labelOutdated || firstGone) {
      closeLabel()
    } else if (changed) {
      val origin = tape.labelOrigin
      val offer =
        when {
          origin?.part != first.id -> LabelOffer.OldFirst
          origin.from != first.asLabelOrigin().from -> LabelOffer.OldStart
          else -> LabelOffer.OldPicture
        }
      updateState { it.copy(offers = it.offers.copy(label = offer)) }
      labelClock = labelClock.restarted(LabelOfferTime, ::closeLabel)
    }
  }

  private fun closeLabel() {
    labelClock?.cancel()
    updateState { it.copy(offers = it.offers.copy(label = null)) }
  }

  fun updateLabel() {
    closeLabel()
    val tape = state.value.tape ?: return
    viewModelScope.launchReporting(Log, "Could not update the label", onFailure = { emit(Event.LabelNotUpdated) }) {
      if (labels.update(tape.id) == null) emit(Event.LabelNotUpdated)
    }
  }

  internal enum class Phase { Loading, Loaded }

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
    // Videos that are gone and play from the tape's own copy.
    val copyOnly: Set<PartId> = emptySet(),
    val probed: Map<PartId, Duration> = emptyMap(),
    val preparing: List<PreparingPart> = emptyList(),
    val rows: List<ContentsEntry> = emptyList(),
    val pictures: Map<PartId, ImageBitmap> = emptyMap(),
    val offers: ContentsOffers = ContentsOffers(),
    val trim: TrimLane? = null,
    // The picture at the playhead, once it is read. The video's stored picture shows until then.
    val still: TapeStill? = null,
  ) {
    val videos: Int
      get() = tape?.parts?.size ?: 0

    val summary: TapeSummary?
      get() =
        tape?.summary(
          gone,
          unmade = preparing.unmadeOn(tape.id),
          failed = preparing.failedByTape()[tape.id].orEmpty(),
        )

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

    fun withRows(): State =
      if (tape == null) this else copy(rows = contentsRows(tape, gone, outside, probed, preparing, copyOnly = copyOnly))
  }

  internal sealed interface Event {
    /**
     * Says [count] videos did not go back, since the tape holds them again.
     */
    data class NotPutBack(
      val count: Int = 1,
    ) : Event

    data object LabelNotUpdated : Event

    /**
     * Opens the system picker for one video, to replace gone video [part].
     */
    data class FindVideo(
      val part: PartId,
    ) : Event

    /**
     * Says the found video cannot be put on the tape.
     */
    data object Unreadable : Event

    data object Failed : Event

    data class AddVideos(
      val tape: TapeId,
    ) : Event

    data object Left : Event

    /**
     * Opens the trim screen on [part].
     */
    data class FineTrim(
      val tape: TapeId,
      val part: PartId,
    ) : Event
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(id: TapeId): TapeContentsModel
  }
}
