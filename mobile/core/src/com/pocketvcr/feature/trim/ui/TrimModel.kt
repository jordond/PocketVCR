package com.pocketvcr.feature.trim.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.trim.TrimOpening
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.fraction
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.trim.TrimOpeningOutcome
import com.pocketvcr.core.model.trim.TrimStep
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.navigation.TrimOrigin
import com.pocketvcr.ui.trim.CloseUpFrame
import com.pocketvcr.ui.trim.CloseUpFrames
import com.pocketvcr.ui.trim.TabLimit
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
import kotlinx.coroutines.launch
import kotlin.time.Duration

private val Log = Logger.withTag("TrimModel")

private const val UnknownAspect = 16f / 9f

/**
 * Holds one untrimmed clip in its own player for the whole visit, so positions are times in the video on the copy's
 * frame grid and nothing is rebuilt while a tab is dragged. `IN` stamps the frame on screen as the first frame kept and
 * `OUT` as the last, so the stored end, which is exclusive, is a frame after it. A null [at] opens at the kept start.
 */
@AssistedInject
internal class TrimModel(
  @Assisted tape: TapeId,
  @Assisted part: PartId,
  @Assisted at: Duration?,
  @Assisted origin: TrimOrigin,
  private val repository: TapeRepository,
  private val opening: TrimOpening,
  players: TapePlayerFactory,
  private val analytics: Analytics,
) : UiStateViewModel<TrimModel.State, TrimModel.Event>(
    State(
      origin = origin,
      notice = if (origin == TrimOrigin.Player && at != null) TrimNotice.FromPlayer else null,
      opensAtPlace = at != null,
    ),
  ) {
  val player: TapePlayer = players.create(viewModelScope)

  private val window =
    CloseUpWindow(CloseUpFrames(player, viewModelScope) { frames -> updateState { it.copy(frames = frames) } })
  private val rehearsal =
    Rehearsal(player, viewModelScope, clip = { copy }, turn = {
      fittedPart?.turn
        ?: PictureTurn.None
    })

  private var tapeId: TapeId? = null
  private var fittedPart: TapePart? = null
  private var copy: VideoRef? = null

  private val playhead = Playhead(player, state = { state.value }, clipStart = { rehearsal.from }, show = ::show)

  private val transport: TrimTransport =
    TrimTransport(
      player = player,
      playhead = playhead,
      rehearsal = rehearsal,
      window = window,
      state = { state.value },
      updateState = ::updateState,
      follow = { tabs.follow(it) },
      moveTo = { tabs.moveTo(it) },
      failed = ::failed,
    )

  private val tabs: TrimTabs =
    TrimTabs(playhead, window, transport, state = { state.value }, updateState = ::updateState)

  init {
    watchPlayer()
    viewModelScope.launchReporting(Log, "Could not open the video to trim", onFailure = { failed(null) }) {
      when (val result = opening.open(tape, part, ::learned)) {
        TrimOpeningOutcome.NotOnTape -> leave()
        is TrimOpeningOutcome.Stopped -> updateState { it.copy(phase = result.stop.phase) }
        is TrimOpeningOutcome.Loaded -> load(result, at)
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
    opened: TrimOpeningOutcome.Loaded,
    at: Duration?,
  ) {
    val stored = opened.stored
    val fitted = opened.fitted
    val length = opened.length
    tapeId = opened.tape
    fittedPart = fitted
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
    player.loadClip(opened.copy, turn = fitted.turn)?.let { return failed(it) }
    updateState { it.copy(phase = TrimPhase.Ready) }
    if (place > Duration.ZERO) playhead.seek(place)
  }

  private fun failed(error: MediaError?) = updateState { it.copy(phase = TrimPhase.Failed(error)) }

  private fun watchPlayer() {
    viewModelScope.launch { player.position(TrimMeasures.Tick).collect(::onPosition) }
    viewModelScope.launch {
      player.state.collect { s ->
        updateState { it.copy(playing = it.ready && s.playing) }
        if (!s.playing) window.paused(state.value.windowStart)
      }
    }
    viewModelScope.launch { player.events.collect(::onEvent) }
  }

  // Only a picture that moves of itself reports a position worth taking: a paused one is set by what moved it.
  private fun onPosition(position: Duration) {
    val current = state.value
    if (!current.ready || !playhead.reliable || rehearsal.swapping) return
    if (current.playing || playhead.searching) applyPosition(position)
  }

  private fun applyPosition(position: Duration) = show(playhead.inVideo(position))

  private fun show(place: Duration) {
    updateState { it.copy(place = place) }
    tabs.follow(place)
  }

  private fun onEvent(event: TapePlayerEvent) {
    when (event) {
      is TapePlayerEvent.SeekCompleted -> {
        playhead.completed(event.position)?.let { show(playhead.frameAt(it)) }
      }
      is TapePlayerEvent.Ended -> {
        transport.ended()
      }
      is TapePlayerEvent.Failed -> {
        failed(event.error)
      }
      TapePlayerEvent.FirstFrameShown, is TapePlayerEvent.ShuttleReachedEdge -> {}
    }
  }

  fun back() {
    if (state.value.ready && state.value.changed) updateState { it.copy(asking = true) } else leave()
  }

  fun leave() = emit(Event.Leave)

  fun carryOn() = updateState { it.copy(asking = false) }

  fun keep() {
    val current = state.value
    val fitted = fittedPart ?: return
    val tape = tapeId ?: return
    if (!current.canKeep) return
    updateState { it.copy(keeping = true, asking = false) }
    // A trim that could not be kept leaves the draft as it is, to be kept again, and says so.
    viewModelScope.launchReporting(Log, "Could not keep the trim", onFailure = {
      updateState { it.copy(keeping = false) }
      emit(Event.NotKept)
    }) {
      val kept = current.draft.keptOn(fitted)
      if (kept != null) {
        repository.setTrim(tape, fitted.id, kept.part.from, kept.part.to)
        // Records which end moved, never its new position.
        analytics.track(AnalyticsEvent.TrimSaved(startMoved = kept.startMoved, endMoved = kept.endMoved))
        leave()
      } else {
        updateState { it.copy(keeping = false) }
      }
    }
  }

  fun wholeVideo() = tabs.wholeVideo()

  fun stamp(tab: TrimTab) = tabs.stamp(tab)

  fun moveTab(
    tab: TrimTab,
    at: Duration,
    stop: TabLimit? = null,
  ) = tabs.moveTab(tab, at, stop)

  fun nudge(
    tab: TrimTab,
    way: TrimWay,
  ) = tabs.nudge(tab, way)

  fun moveTo(at: Duration) = tabs.moveTo(at)

  fun beginScrub() {
    if (state.value.ready) playhead.beginScrub(state.value.previewing)
  }

  fun endScrub() = tabs.endScrub()

  fun playPause() = transport.playPause()

  fun outer(way: TrimWay) = transport.outer(way)

  fun search(
    way: TrimWay,
    held: Boolean,
  ) = transport.search(way, held)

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

  fun preview() = transport.preview()

  /**
   * A picture that plays in the background would go on making sound. The player is paused even when it is not playing,
   * since one that is loading again after a failure plays once it has loaded.
   */
  fun background() {
    if (state.value.playing || state.value.previewing) playPause() else player.pause()
  }

  override fun onCleared() = release()

  internal fun release() {
    window.release()
    player.close()
  }

  @Immutable
  data class State(
    val phase: TrimPhase = TrimPhase.Opening,
    val origin: TrimOrigin = TrimOrigin.Shelf,
    /**
     * Counted from 1.
     */
    val number: Int = 1,
    val of: Int = 1,
    /**
     * Tape time at which this video starts.
     */
    val tapeMark: Duration = Duration.ZERO,
    /**
     * In the video's own time.
     */
    val stored: TrimDraft = TrimDraft.whole(Duration.ZERO),
    val baseline: TrimDraft = TrimDraft.whole(Duration.ZERO),
    val draft: TrimDraft = TrimDraft.whole(Duration.ZERO),
    /**
     * The stored trim no longer fits the video, so the draft is the fitted one.
     */
    val unfit: Boolean = false,
    /**
     * In the video's own time.
     */
    val place: Duration = Duration.ZERO,
    val playing: Boolean = false,
    val previewing: Boolean = false,
    val zoomed: Boolean = false,
    val windowStart: Duration = Duration.ZERO,
    val frames: List<CloseUpFrame> = emptyList(),
    val notice: TrimNotice? = null,
    val asking: Boolean = false,
    val keeping: Boolean = false,
    val opensAtPlace: Boolean = false,
    val pictureAspect: Float = UnknownAspect,
  ) {
    val ready: Boolean
      get() = phase == TrimPhase.Ready

    val length: Duration
      get() = draft.length

    val changed: Boolean
      get() = draft != baseline

    val windowEnd: Duration
      get() = windowStart + TrimMeasures.CloseUp

    /**
     * The video's own end is a frame after it.
     */
    val lastFrame: Duration
      get() = draft.lastFrame
  }

  sealed interface Event {
    data object Leave : Event

    data object NotKept : Event
  }

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(
      tape: TapeId,
      part: PartId,
      at: Duration?,
      origin: TrimOrigin,
    ): TrimModel
  }
}
