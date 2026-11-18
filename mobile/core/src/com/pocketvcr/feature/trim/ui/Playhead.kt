package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.platform.media.TapePlayer
import kotlin.math.absoluteValue
import kotlin.time.Duration

/**
 * What the model knows of where the player's picture is going. Filmstrip emits one completion for
 * each seek, a replaced seek completes at its own position, and a scrub seek lands on a sync
 * sample up to half a second early, so only the newest completion counts, and after a scrub only
 * the exact settle does.
 */
internal class Playhead(
  private val player: TapePlayer,
  private val state: () -> TrimModel.State,
  /** Where the clip that is loaded starts in the video, null for the whole clip. */
  private val clipStart: () -> Duration?,
  /** Takes a place for the picture, which the screen then shows. */
  private val show: (Duration) -> Unit,
) {
  private var pending = 0
  private var requested = Duration.ZERO
  private var relaxed = false

  var scrubbing = false
    private set

  var searching = false
    private set

  /** The scrub the player was told of, which is the one to end: a rehearsal's picture is not the player's to scrub. */
  private var playerScrubbing = false

  /** Whether a position the player reports is where the picture is, and not where an older seek left it. */
  val reliable: Boolean
    get() = pending == 0 && !scrubbing

  fun seek(shown: Duration) {
    pending++
    requested = shown
    relaxed = scrubbing
    player.seekTo(shown)
  }

  /** A position of the player as a time in the video, which a rehearsal's clip counts from its own start. */
  fun inVideo(position: Duration): Duration =
    ((clipStart() ?: Duration.ZERO) + position).coerceIn(Duration.ZERO, state().lastFrame)

  /**
   * The frame that is on screen when the player is at [position]: the one the position is in, not the
   * nearest, which is the next frame for the second half of every frame.
   */
  fun frameAt(position: Duration): Duration {
    val last = state().lastFrame
    val at = inVideo(position)
    return if (at >= last) last else FrameGrid.floor(at)
  }

  /**
   * A picture that stopped is put on [frame] exactly, and the place is that frame, so that a step or
   * a stamp starts from the frame on screen and not from wherever in it the player came to rest.
   */
  fun rest(frame: Duration) {
    show(frame)
    seek(frame)
  }

  /**
   * The place is the frame shown once paused: the position flow is floored to a tick and gives none
   * on stopping. On Android filmstrip's own position can still be two slots behind the picture after
   * a pause (fixed upstream, unreleased), so this is tested again on a device when the next
   * filmstrip release is taken.
   */
  fun settle() = rest(frameAt(player.currentPosition()))

  /**
   * The frame the picture is on now. While it plays the place is read from a position that is floored
   * to a tick, so the exact one is asked for.
   */
  fun placeNow(): Duration = if (state().playing) frameAt(player.currentPosition()) else state().place

  /** A seek is on its way that the player was not given by [seek]: the whole clip was loaded and put at [at]. */
  fun expect(at: Duration) {
    pending = 1
    requested = at
    relaxed = false
  }

  /** Counts a completion. The position it lands on is the picture's when it is the newest and exact, else null. */
  fun completed(position: Duration): Duration? {
    pending = (pending - 1).coerceAtLeast(0)
    if (!reliable) return null
    if (relaxed) {
      if ((position - requested).absoluteValue > FrameGrid.Frame) return null
      relaxed = false
    }
    return position
  }

  /** Playing moves the picture of itself, so no seek is still to be waited for. */
  fun forget() {
    pending = 0
    relaxed = false
  }

  fun beginScrub(rehearsing: Boolean): Boolean {
    if (scrubbing) return false
    scrubbing = true
    playerScrubbing = !rehearsing
    if (playerScrubbing) player.beginScrub()
    return true
  }

  fun endScrub() {
    if (!scrubbing) return
    scrubbing = false
    if (playerScrubbing) player.endScrub()
    playerScrubbing = false
  }

  fun search(rate: Float) {
    searching = true
    player.beginShuttle(rate)
  }

  fun endSearch() {
    if (!searching) return
    searching = false
    player.endShuttle()
  }
}
