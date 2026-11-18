package com.pocketvcr.feature.trim.ui

import kotlin.time.Duration

/**
 * The close-up's window along the video: opened around the place, moved when the place leaves it,
 * and its pictures taken again each time. Taking pictures stutters the decoder, so they wait for the
 * picture to be paused.
 */
internal class CloseUpWindow(
  private val frames: CloseUpFrames,
  private val state: () -> TrimModel.State,
  private val update: ((TrimModel.State) -> TrimModel.State) -> Unit,
) {
  /** The pictures were stopped or put off while the picture plays, and are taken when it pauses. */
  private var waiting = false

  fun toggle() {
    val current = state()
    if (!current.canZoom) return
    if (current.zoomed) {
      waiting = false
      frames.clear()
      update { it.copy(zoomed = false, notice = null) }
    } else {
      val start = windowAround(current.place, current.length)
      update { it.copy(zoomed = true, windowStart = start, notice = null) }
      load(start)
    }
  }

  /** The window moves when [place] leaves it, and the pictures along it are taken again. */
  fun follow(place: Duration) {
    val current = state()
    if (!current.zoomed || (place >= current.windowStart && place <= current.windowEnd)) return
    val start = windowAround(place, current.length)
    update { it.copy(windowStart = start) }
    load(start)
  }

  /** The picture plays: what is still being taken is cut short, to be taken again once it pauses. */
  fun playing() {
    if (frames.pause()) waiting = true
  }

  fun paused() {
    if (waiting) load(state().windowStart)
  }

  fun release() = frames.release()

  private fun load(start: Duration) {
    if (state().playing) {
      waiting = true
      frames.clear()
      return
    }
    waiting = false
    frames.load(frameTimes(start))
  }
}
