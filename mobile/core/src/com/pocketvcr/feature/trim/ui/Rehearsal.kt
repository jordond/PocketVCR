package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.ClipSpan
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration

/**
 * `PREVIEW`: the part is played from a clip trimmed to it, loaded once, since iOS cannot hold a
 * playback range (M0.6). While it plays the player's positions count from [from], the part's start.
 * Ending it puts the whole clip back, paused where it is told. The two loads never overlap.
 */
internal class Rehearsal(
  private val player: TapePlayer,
  private val scope: CoroutineScope,
  private val clip: () -> VideoRef?,
) {
  private val loading = Mutex()
  private var job: Job? = null
  private var putBack: Job? = null

  /** The part the trimmed clip is of while it plays, else null. */
  var span: ClipSpan? = null
    private set

  /** Where the trimmed clip began in the video while it plays, else null. */
  val from: Duration?
    get() = span?.from

  /** The whole clip is being put back, so the rehearsal is over though its clip may still be the one loaded. */
  val ending: Boolean
    get() = putBack?.isActive == true

  /** A clip is being loaded, so a position read now is of the clip that is going and not the one that is coming. */
  var swapping = false
    private set

  /**
   * Starts playing [span]. [onFailed] hears of a clip that would not load, and [started] of one that
   * plays. [forgetSeeks] is called once the clip is in, since a seek that was in flight is lost in the swap.
   */
  fun start(
    span: ClipSpan,
    stopSearch: () -> Unit,
    forgetSeeks: () -> Unit,
    started: () -> Unit,
    onFailed: (MediaError) -> Unit,
  ) {
    val whole = clip() ?: return
    job?.cancel()
    putBack = null
    job =
      scope.launch {
        loading.withLock {
          stopSearch()
          player.pause()
          started()
          val error = swap { player.loadClip(whole, span) }
          if (error != null) return@withLock onFailed(error)
          this@Rehearsal.span = span
          forgetSeeks()
          player.play()
        }
      }
  }

  /**
   * Puts the whole clip back, paused at [at], and then [done]. The player is paused whatever ended
   * the rehearsal: on Android its wish to play outlasts the end of a clip and is taken on by the clip
   * loaded next. The clip is loaded at [at], so the first picture it shows is that frame and not the
   * video's first. The seek that follows is the one
   * that is known to land on the exact frame and to be reported, and [seeking] is told of it.
   */
  fun end(
    at: Duration,
    seeking: () -> Unit,
    done: () -> Unit,
    onFailed: (MediaError) -> Unit,
  ) {
    val whole = clip() ?: return
    job?.cancel()
    val ending =
      scope.launch {
        loading.withLock {
          player.pause()
          span = null
          val error = swap { player.loadClip(whole, startAt = at) }
          if (error != null) return@withLock onFailed(error)
          seeking()
          player.seekTo(at)
          done()
        }
      }
    job = ending
    putBack = ending
  }

  private suspend fun swap(load: suspend () -> MediaError?): MediaError? {
    swapping = true
    try {
      return load()
    } finally {
      swapping = false
    }
  }
}
