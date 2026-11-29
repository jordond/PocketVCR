package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.platform.media.ClipSpan
import com.pocketvcr.core.platform.media.TapePlayer
import kotlin.time.Duration

internal class TrimTransport(
  private val player: TapePlayer,
  private val playhead: Playhead,
  private val rehearsal: Rehearsal,
  private val window: CloseUpWindow,
  private val state: () -> TrimModel.State,
  private val updateState: ((TrimModel.State) -> TrimModel.State) -> Unit,
  private val follow: (Duration) -> Unit,
  private val moveTo: (Duration) -> Unit,
  private val failed: (MediaError?) -> Unit,
) {
  /**
   * The whole clip was set playing and has not been stopped since, so an end the player reports is
   * that clip's own, and not the end of a rehearsal's clip reported after the whole one was put back.
   */
  private var wholeClipRuns = false

  fun ended() {
    if (state().previewing) {
      finishPreview()
    } else if (wholeClipRuns) {
      wholeClipRuns = false
      // The player rests on the video's end, a frame past the last one, where a step back would show the
      // same picture. It is paused first: a player that still means to play would start again from the seek.
      player.pause()
      playhead.rest(state().lastFrame)
      updateState { it.copy(notice = TrimNotice.VideoEnd) }
    }
  }

  fun playPause() {
    val current = state()
    if (!current.ready) return
    when {
      current.previewing -> {
        leavePreview(playhead.placeNow())
      }
      current.playing -> {
        wholeClipRuns = false
        player.pause()
        playhead.settle()
        updateState { it.copy(notice = TrimNotice.Paused) }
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

  fun outer(way: TrimWay) {
    val current = state()
    if (!current.ready) return
    if (current.previewing) {
      leavePreview(playhead.placeNow())
    } else if (current.playing) {
      moveTo(current.place + TrimMeasures.Jump * way.sign)
    } else {
      val place = (current.place + FrameGrid.Frame * way.sign).coerceIn(Duration.ZERO, current.lastFrame)
      if (place != current.place) player.stepFrames(way.sign)
      updateState { it.copy(place = place, notice = TrimNotice.Paused) }
      follow(place)
    }
  }

  fun search(
    way: TrimWay,
    held: Boolean,
  ) {
    val current = state()
    if (!current.ready) return
    if (current.previewing) {
      if (held) leavePreview(playhead.placeNow())
    } else if (held && player.supportsShuttle) {
      playhead.search(TrimMeasures.SearchRate * way.sign)
    } else if (!held) {
      playhead.endSearch()
    }
  }

  fun preview() {
    val current = state()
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
   * The state shows the rehearsal until the clip is back, and a clip that cannot be loaded is [failed].
   */
  fun leavePreview(at: Duration) {
    wholeClipRuns = false
    rehearsal.end(
      at = at,
      seeking = { playhead.expect(at) },
      done = {
        updateState { it.copy(previewing = false, place = at, notice = null) }
        follow(at)
      },
      onFailed = failed,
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
}
