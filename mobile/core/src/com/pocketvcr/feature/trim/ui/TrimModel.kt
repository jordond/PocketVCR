package com.pocketvcr.feature.trim.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.TrimResult
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.fraction
import com.pocketvcr.core.domain.tape.withTrim
import com.pocketvcr.core.domain.trim.TrimOpened
import com.pocketvcr.core.domain.trim.TrimOpening
import com.pocketvcr.core.domain.trim.TrimStep
import com.pocketvcr.core.platform.media.ClipSpan
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.ui.navigation.TrimOrigin
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** What a picture is drawn in until the video says its own shape. */
private const val UnknownAspect = 16f / 9f

/**
 * The trim screen: it holds one untrimmed clip of the video's copy in its own player for the
 * whole visit, so positions are times in the video on the copy's frame grid and nothing is rebuilt
 * while a tab is dragged. The part being chosen is a draft held here, and it is written once, on
 * "Keep this part", through [withTrim] and [TapeRepository.setTrim]. Nothing can be trimmed until
 * the video's copy is made, which is waited for first.
 *
 * `IN` stamps the frame on screen as the first frame kept and `OUT` as the last frame kept, so the
 * stored end, which is exclusive, is a frame after it.
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class TrimModel(
  private val repository: TapeRepository,
  private val opening: TrimOpening,
  players: TapePlayerFactory,
  private val analytics: Analytics,
) : UiStateViewModel<TrimModel.State, TrimModel.Event>(State()) {
  /** The player that holds the clip, which the screen draws the picture of. */
  val player: TapePlayer = players.create(viewModelScope)

  private val window =
    CloseUpWindow(CloseUpFrames(player, viewModelScope) { frames -> updateState { it.copy(frames = frames) } })
  private val rehearsal = Rehearsal(player, viewModelScope) { copy }

  private var opened = false

  /** A tab is held and dragged, so the window stays where it is until the finger is up. */
  private var holdingTab = false
  private var tapeId: TapeId? = null
  private var part: TapePart? = null
  private var copy: VideoRef? = null

  private val playhead = Playhead(player, state = { state.value }, clipStart = { rehearsal.from }, show = ::show)

  /**
   * The whole clip was set playing and has not been stopped since, so an end the player reports is
   * that clip's own, and not the end of a rehearsal's clip reported after the whole one was put back.
   */
  private var wholeClipRuns = false

  /** Starts on [part] of [tape], paused at [at] in the video. Only the first call has an effect. */
  fun open(
    tape: TapeId,
    part: PartId,
    at: Duration?,
    origin: TrimOrigin,
  ) {
    if (opened) return
    opened = true
    updateState {
      it.copy(
        origin = origin,
        notice = if (origin == TrimOrigin.Player && at != null) Notice.FromPlayer else null,
        opensAtPlace = at != null,
      )
    }
    watchPlayer()
    viewModelScope.launch {
      when (val result = opening.open(tape, part, ::learned)) {
        TrimOpened.NotOnTape -> leave()
        is TrimOpened.Stopped -> updateState { it.copy(phase = result.stop.phase) }
        is TrimOpened.Loaded -> load(result, at)
      }
    }
  }

  private fun learned(step: TrimStep) =
    when (step) {
      is TrimStep.Numbered -> {
        updateState { it.copy(number = step.numbering.number, of = step.numbering.of, tapeMark = step.numbering.mark) }
      }
      is TrimStep.Shaped -> {
        updateState { it.copy(pictureAspect = step.aspect) }
      }
      is TrimStep.Preparing -> {
        updateState { it.copy(phase = it.phase.preparedTo(step.progress.stage, step.progress.fraction)) }
      }
    }

  private suspend fun load(
    opened: TrimOpened.Loaded,
    at: Duration?,
  ) {
    val stored = opened.stored
    val fitted = opened.fitted
    val length = opened.length
    tapeId = opened.tape
    part = fitted
    copy = opened.copy
    val baseline = TrimDraft.of(fitted.from, fitted.to, length)
    // Opened from the shelf or the list, with no place of its own, it is at the kept Start: that is
    // the first frame the tape plays of it, and the one a trim is most often moved from.
    val place = (at ?: baseline.from).coerceIn(Duration.ZERO, baseline.lastFrame)
    updateState {
      it.copy(
        stored = TrimDraft.of(stored.from, stored.to, length),
        baseline = baseline,
        draft = baseline,
        unfit = fitted.from != stored.from || fitted.to != stored.to,
        place = place,
      )
    }
    player.loadClip(opened.copy)?.let { return failed(it) }
    updateState { it.copy(phase = Phase.Ready) }
    if (place > Duration.ZERO) playhead.seek(place)
  }

  private fun failed(error: MediaError?) = updateState { it.copy(phase = Phase.Failed(error)) }

  private fun watchPlayer() {
    viewModelScope.launch { player.position(Trim.Tick).collect(::onPosition) }
    viewModelScope.launch {
      player.state.collect { s ->
        updateState { it.copy(playing = it.ready && s.playing) }
        if (!s.playing) window.paused(state.value.windowStart)
      }
    }
    viewModelScope.launch { player.events.collect(::onEvent) }
  }

  /** Only a picture that moves of itself reports a position worth taking: a paused one is set by what moved it. */
  private fun onPosition(position: Duration) {
    val current = state.value
    if (!current.ready || !playhead.reliable || rehearsal.swapping) return
    if (current.playing || playhead.searching) applyPosition(position)
  }

  private fun applyPosition(position: Duration) = show(playhead.inVideo(position))

  private fun show(place: Duration) {
    updateState { it.copy(place = place) }
    follow(place)
  }

  private fun onEvent(event: TapePlayerEvent) {
    when (event) {
      is TapePlayerEvent.SeekCompleted -> {
        playhead.completed(event.position)?.let { show(playhead.frameAt(it)) }
      }
      is TapePlayerEvent.Ended -> {
        if (state.value.previewing) {
          finishPreview()
        } else if (wholeClipRuns) {
          wholeClipRuns = false
          // The player rests on the video's end, a frame past the last one, where a step back would show the
          // same picture. It is paused first: a player that still means to play would start again from the seek.
          player.pause()
          playhead.rest(state.value.lastFrame)
          updateState { it.copy(notice = Notice.VideoEnd) }
        }
      }
      is TapePlayerEvent.Failed -> {
        failed(event.error)
      }
      TapePlayerEvent.FirstFrameShown, is TapePlayerEvent.ShuttleReachedEdge -> {}
    }
  }

  /** Back asks "Keep this trim?" when there is a change, and leaves when there is none. */
  fun back() {
    if (state.value.ready && state.value.changed) updateState { it.copy(asking = true) } else leave()
  }

  /** "Don't keep it": leaves with nothing written. */
  fun leave() = emit(Event.Leave)

  /** "Carry on trimming". */
  fun carryOn() = updateState { it.copy(asking = false) }

  /** "Keep this part": the one write of the visit, and then the screen is done. */
  fun keep() {
    val current = state.value
    val fitted = part ?: return
    val tape = tapeId ?: return
    if (!current.canKeep) return
    updateState { it.copy(keeping = true, asking = false) }
    viewModelScope.launch {
      val draft = current.draft
      val trimmed = fitted.withTrim(draft.from.takeIf { it > Duration.ZERO }, draft.to.takeIf { it < draft.length })
      if (trimmed is TrimResult.Trimmed) {
        repository.setTrim(tape, fitted.id, trimmed.part.from, trimmed.part.to)
        // Which end moved, never to where.
        analytics.track(
          AnalyticsEvent.TrimSaved(
            startMoved = trimmed.part.from != fitted.from,
            endMoved = trimmed.part.to != fitted.to,
          ),
        )
        leave()
      } else {
        updateState { it.copy(keeping = false) }
      }
    }
  }

  /**
   * "Whole video": the draft is the whole video, and nothing is stored until it is kept. A rehearsal
   * is ended first, as a stamp ends it, since it is of the part the draft had.
   */
  fun wholeVideo() {
    if (!state.value.canClear) return
    if (state.value.previewing) leavePreview(playhead.placeNow())
    updateState { it.copy(draft = TrimDraft.whole(it.length), notice = null) }
  }

  /**
   * `IN` and `OUT` take the frame the picture is at and do nothing else, except that a rehearsal is
   * ended first, since its picture is the trimmed clip's.
   */
  fun stamp(tab: Tab) {
    if (!state.value.ready) return
    val at = playhead.placeNow()
    if (state.value.previewing) leavePreview(at)
    setTab(tab, at)
  }

  /** Moves [tab] to the frame at [at], and gives the time it ended up at. */
  private fun setTab(
    tab: Tab,
    at: Duration,
    pushedAgainst: Stop? = null,
  ): Duration {
    val move = state.value.draft.tabMoved(tab, at, pushedAgainst)
    updateState { it.copy(draft = move.draft, notice = move.notice) }
    return move.draft.at(tab)
  }

  /**
   * A tab dragged: the picture goes to where it stopped, so the frame can be judged. The window
   * stays put while the tab is held, so a tab dragged to its edge stops at the edge, and it follows
   * on release. A tab that is outside the window and has not moved stays where it is. [stop] is the
   * stop the finger pushes the tab against, which the display says as it does for a stamp.
   */
  fun moveTab(
    tab: Tab,
    at: Duration,
    stop: Stop? = null,
  ) {
    val current = state.value
    if (!current.ready) return
    holdingTab = true
    val held = at == current.draft.at(tab)
    placeTab(tab, if (current.zoomed && !held) at.coerceIn(current.windowStart, current.windowEnd) else at, stop)
  }

  private fun placeTab(
    tab: Tab,
    at: Duration,
    pushedAgainst: Stop? = null,
  ) {
    val stopped = setTab(tab, at, pushedAgainst)
    val notice = state.value.notice
    moveTo(stopped)
    if (notice != null) updateState { it.copy(notice = notice) }
  }

  /** A tab moved one step, as a screen reader does. */
  fun nudge(
    tab: Tab,
    way: Way,
  ) {
    if (state.value.ready) placeTab(tab, state.value.draft.at(tab) + Trim.Nudge * way.sign)
  }

  /** Brings the picture to [at], which also leaves a rehearsal, since a rehearsal's picture is the trimmed clip's. */
  fun moveTo(at: Duration) {
    val current = state.value
    if (!current.ready) return
    val place = at.coerceIn(Duration.ZERO, current.lastFrame)
    updateState { it.copy(place = place, notice = if (at >= it.length) Notice.VideoEnd else null) }
    follow(place)
    if (current.previewing) leavePreview(place) else playhead.seek(place)
  }

  /** A finger went down on the bar or on a tab. */
  fun beginScrub() {
    if (state.value.ready) playhead.beginScrub(state.value.previewing)
  }

  /** The finger is up: the player settles on the exact frame, which is where the place already is. */
  fun endScrub() {
    playhead.endScrub()
    if (!holdingTab) return
    holdingTab = false
    follow(state.value.place)
  }

  fun playPause() {
    val current = state.value
    if (!current.ready) return
    when {
      current.previewing -> {
        leavePreview(playhead.placeNow())
      }
      current.playing -> {
        wholeClipRuns = false
        player.pause()
        playhead.settle()
        updateState { it.copy(notice = Notice.Paused) }
      }
      else -> {
        playhead.forget()
        updateState { it.copy(notice = null) }
        wholeClipRuns = true
        player.play()
        window.playing()
      }
    }
  }

  /** Paused, the outer keys step one frame. Playing, they jump. A rehearsal is ended by any transport key. */
  fun outer(way: Way) {
    val current = state.value
    if (!current.ready) return
    if (current.previewing) {
      leavePreview(playhead.placeNow())
    } else if (current.playing) {
      moveTo(current.place + Trim.Jump * way.sign)
    } else {
      val place = (current.place + FrameGrid.Frame * way.sign).coerceIn(Duration.ZERO, current.lastFrame)
      if (place != current.place) player.stepFrames(way.sign)
      updateState { it.copy(place = place, notice = Notice.Paused) }
      follow(place)
    }
  }

  /** An outer key held while the picture plays is picture search, at the deck's first rate. */
  fun search(
    way: Way,
    held: Boolean,
  ) {
    val current = state.value
    if (!current.ready) return
    if (current.previewing) {
      if (held) leavePreview(playhead.placeNow())
    } else if (held && player.supportsShuttle) {
      playhead.search(Trim.SearchRate * way.sign)
    } else if (!held) {
      playhead.endSearch()
    }
  }

  fun toggleZoom() {
    val current = state.value
    if (!current.canZoom) return
    if (current.zoomed) {
      window.close()
      updateState { it.copy(zoomed = false, notice = null) }
    } else {
      val start = window.open(current.place, current.length, current.playing)
      updateState { it.copy(zoomed = true, windowStart = start, notice = null) }
    }
  }

  private fun follow(place: Duration) {
    if (holdingTab) return
    window.follow(state.value, place)?.let { start -> updateState { it.copy(windowStart = start) } }
  }

  fun preview() {
    val current = state.value
    if (!current.ready) return
    if (current.previewing) return leavePreview(playhead.placeNow())
    val draft = current.draft
    rehearsal.start(
      span = ClipSpan(draft.from, draft.to),
      stopSearch = playhead::endSearch,
      forgetSeeks = playhead::forget,
      started = { updateState { it.copy(previewing = true, notice = null, place = draft.from) } },
      onFailed = { error ->
        updateState { it.copy(previewing = false) }
        failed(error)
      },
    )
  }

  /**
   * The rehearsal ran to the part's end: the whole clip is back, paused on the last frame kept, which
   * is the rehearsed part's and not the draft's, since the draft may have moved on. A rehearsal that
   * is already being ended has its place, and keeps it. The player is paused here too, though its clip
   * has ended: one that still means to play would run the whole clip on from that frame.
   */
  private fun finishPreview() {
    val span = rehearsal.span ?: return
    if (rehearsal.ending) return
    leavePreview((span.to - FrameGrid.Frame).coerceAtLeast(span.from))
  }

  private fun leavePreview(at: Duration) {
    wholeClipRuns = false
    rehearsal.end(
      at = at,
      seeking = { playhead.expect(at) },
      done = {
        updateState { it.copy(previewing = false, place = at, notice = null) }
        follow(at)
      },
      onFailed = ::failed,
    )
  }

  /** The screen went to the background, where a picture that plays would go on making sound. */
  fun background() {
    if (state.value.playing || state.value.previewing) playPause()
  }

  override fun onCleared() = release()

  /** Lets go of the player and of the pictures along the close-up, which nothing draws any more. */
  internal fun release() {
    window.release()
    player.close()
  }

  @Immutable
  data class State(
    val phase: Phase = Phase.Opening,
    val origin: TrimOrigin = TrimOrigin.Shelf,
    /** This video's place among the tape's videos, counted from 1, and how many there are. */
    val number: Int = 1,
    val of: Int = 1,
    /** The tape time at which this video starts, as the tape has it. */
    val tapeMark: Duration = Duration.ZERO,
    /** The part as stored, in the video's own time. */
    val stored: TrimDraft = TrimDraft.whole(Duration.ZERO),
    /** What the screen opened with: the stored part fitted to the video as it is now. */
    val baseline: TrimDraft = TrimDraft.whole(Duration.ZERO),
    val draft: TrimDraft = TrimDraft.whole(Duration.ZERO),
    /** The stored trim no longer fits the video, so the draft is the fitted one. */
    val unfit: Boolean = false,
    /** Where the picture is, in the video's own time. */
    val place: Duration = Duration.ZERO,
    val playing: Boolean = false,
    /** The trimmed clip is loaded and plays, with the `PREVIEW` key held down. */
    val previewing: Boolean = false,
    val zoomed: Boolean = false,
    val windowStart: Duration = Duration.ZERO,
    val frames: List<CloseUpFrame> = emptyList(),
    val notice: Notice? = null,
    /** The question on back is up. */
    val asking: Boolean = false,
    val keeping: Boolean = false,
    /** The screen was opened at a place in the video, which is the only time it has a place on the tape to say. */
    val opensAtPlace: Boolean = false,
    /** The video's shape, which its picture is drawn in. */
    val pictureAspect: Float = UnknownAspect,
  ) {
    val ready: Boolean
      get() = phase == Phase.Ready

    val length: Duration
      get() = draft.length

    /** The user has moved the draft away from what the screen opened with. */
    val changed: Boolean
      get() = draft != baseline

    val windowEnd: Duration
      get() = windowStart + Trim.CloseUp

    /** The last frame, which is as far as the picture can be: the video's own end is a frame after it. */
    val lastFrame: Duration
      get() = draft.lastFrame
  }

  sealed interface Event {
    /** The screen is done: back to where it was opened from. */
    data object Leave : Event
  }
}
