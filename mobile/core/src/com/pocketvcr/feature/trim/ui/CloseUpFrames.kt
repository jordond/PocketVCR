package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.platform.media.ClipFrame
import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** A picture that was drawn a moment ago may still be on its way to the screen when its frame is let go. */
private val ReleaseGrace = 500.milliseconds

/**
 * The small pictures along the close-up: taken from the player for one window at a time, reported
 * as each is ready, and let go of once nothing draws them. Moving the window cancels what is still
 * being taken.
 */
internal class CloseUpFrames(
  private val player: TapePlayer,
  private val scope: CoroutineScope,
  private val report: (List<CloseUpFrame>) -> Unit,
) {
  private var job: Job? = null
  private var held = emptyList<ClipFrame>()
  private val retired = mutableListOf<ClipFrame>()

  /** Takes the pictures at [times], dropping those of the window before. */
  fun load(times: List<Duration>) {
    clear()
    job =
      scope.launch {
        var shown = emptyList<CloseUpFrame>()
        player.frames(times, Trim.FramePx).collect { frame ->
          held = held + frame
          shown = shown + CloseUpFrame(frame.at, frame.thumbnail.image)
          report(shown)
        }
      }
  }

  /** Stops what is still being taken and keeps what is shown. True when something was cut short. */
  fun pause(): Boolean {
    val running = job?.isActive == true
    if (running) job?.cancel()
    return running
  }

  /** Stops taking pictures and drops those shown. */
  fun clear() {
    job?.cancel()
    job = null
    report(emptyList())
    val old = held
    held = emptyList()
    if (old.isEmpty()) return
    retired += old
    // The delay must outlive the screen: a closed model still owes the frames their release.
    scope.launch {
      withContext(NonCancellable) {
        delay(ReleaseGrace)
        old.forEach { frame -> if (retired.remove(frame)) frame.close() }
      }
    }
  }

  /** Lets go of everything at once, as the screen is gone. A frame is closed once, here or when its grace is over, whichever comes first. */
  fun release() {
    job?.cancel()
    val all = held + retired
    held = emptyList()
    retired.clear()
    all.forEach { it.close() }
  }
}
