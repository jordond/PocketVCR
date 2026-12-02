package com.pocketvcr.ui.trim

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

// A picture drawn a moment ago may still be on its way to the screen when its frame is let go.
private val ReleaseGrace = 500.milliseconds

/**
 * Lets a picture go once nothing draws it. Moving the window cancels what is still being taken.
 */
internal class CloseUpFrames(
  private val player: TapePlayer,
  private val scope: CoroutineScope,
  private val report: (List<CloseUpFrame>) -> Unit,
) {
  private var job: Job? = null
  private var held = emptyList<ClipFrame>()
  private val retired = mutableListOf<ClipFrame>()
  private var wanted: Duration? = null

  fun load(
    times: List<Duration>,
    heightPx: Int,
  ) {
    clear()
    job =
      scope.launch {
        var shown = emptyList<CloseUpFrame>()
        player.frames(times, heightPx).collect { frame ->
          held = held + frame
          shown = shown + CloseUpFrame(frame.at, frame.thumbnail.image)
          report(shown)
        }
      }
  }

  /**
   * Takes the one picture at [time] and keeps the last one shown until it is ready. A time asked for while a picture
   * is being taken waits its turn, and only the newest waits, so a handle that keeps moving still gets pictures.
   */
  fun follow(
    time: Duration,
    heightPx: Int,
  ) {
    wanted = time
    if (job?.isActive == true) return
    job =
      scope.launch {
        while (true) {
          val next = wanted ?: break
          wanted = null
          player.frames(listOf(next), heightPx).collect { frame ->
            val old = held
            held = listOf(frame)
            report(listOf(CloseUpFrame(frame.at, frame.thumbnail.image)))
            retire(old)
          }
        }
      }
  }

  fun pause(): Boolean {
    val running = job?.isActive == true
    if (running) job?.cancel()
    return running
  }

  fun clear() {
    wanted = null
    job?.cancel()
    job = null
    report(emptyList())
    val old = held
    held = emptyList()
    retire(old)
  }

  private fun retire(old: List<ClipFrame>) {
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

  /**
   * Lets go of everything at once, as the screen is gone. A frame is closed once, here or when its grace is over,
   * whichever comes first.
   */
  fun release() {
    wanted = null
    job?.cancel()
    val all = held + retired
    held = emptyList()
    retired.clear()
    all.forEach { it.close() }
  }
}
