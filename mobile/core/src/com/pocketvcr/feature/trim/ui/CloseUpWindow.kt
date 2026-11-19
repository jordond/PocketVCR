package com.pocketvcr.feature.trim.ui

import kotlin.time.Duration

/**
 * The close-up's window along the video: opened around the place, moved when the place leaves it,
 * and its pictures taken again each time. Taking pictures stutters the decoder, so they wait for the
 * picture to be paused. Where the window is, the model holds: this says where it goes.
 */
internal class CloseUpWindow(
  private val frames: CloseUpFrames,
) {
  /** The pictures were stopped or put off while the picture plays, and are taken when it pauses. */
  private var waiting = false

  /** The start of a window opened around [place], whose pictures are being taken. */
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

  /** The window's new start when [place] has left the open window of [current], whose pictures are taken again. Null when it stays. */
  fun follow(
    current: TrimModel.State,
    place: Duration,
  ): Duration? {
    if (!current.zoomed || (place >= current.windowStart && place <= current.windowEnd)) return null
    val start = windowAround(place, current.length)
    load(start, current.playing)
    return start
  }

  /** The picture plays: what is still being taken is cut short, to be taken again once it pauses. */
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
    frames.load(frameTimes(start))
  }
}
