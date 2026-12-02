package com.pocketvcr.feature.trim.ui

import com.pocketvcr.ui.trim.CloseUpFrames
import kotlin.time.Duration

/**
 * Taking pictures stutters the decoder, so they wait for the picture to be paused. The model holds where the window is:
 * this says where it goes.
 */
internal class CloseUpWindow(
  private val frames: CloseUpFrames,
) {
  private var waiting = false

  fun open(
    place: Duration,
    length: Duration,
    playing: Boolean,
  ): Duration {
    val start = windowAround(place, length)
    load(start, playing)
    return start
  }

  fun close() {
    waiting = false
    frames.clear()
  }

  fun follow(
    current: TrimModel.State,
    place: Duration,
  ): Duration? {
    if (!current.zoomed || (place >= current.windowStart && place <= current.windowEnd)) return null
    val start = windowAround(place, current.length)
    load(start, current.playing)
    return start
  }

  /**
   * What is still being taken is cut short, to be taken again once the picture pauses.
   */
  fun playing() {
    if (frames.pause()) waiting = true
  }

  fun paused(windowStart: Duration) {
    if (waiting) load(windowStart, playing = false)
  }

  fun release() = frames.release()

  private fun load(
    start: Duration,
    playing: Boolean,
  ) {
    if (playing) {
      waiting = true
      frames.clear()
      return
    }
    waiting = false
    frames.load(frameTimes(start), TrimMeasures.FramePx)
  }
}
