package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ClipSpan
import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration

/**
 * `PREVIEW`: the part is played from a clip trimmed to it, loaded once, since iOS cannot hold a
 * playback range. While it plays the player's positions count from [from], the part's start.
 * Ending it puts the whole clip back, paused where it is told. The two loads never overlap.
 */
internal class Rehearsal(
  private val player: TapePlayer,
  private val scope: CoroutineScope,
  private val clip: () -> VideoRef?,
  private val turn: () -> PictureTurn = { PictureTurn.None },
) {
  private val loading = Mutex()
  private var job: Job? = null
  private var putBack: Job? = null

  var span: ClipSpan? = null
    private set

  val from: Duration?
    get() = span?.from

  /**
   * The rehearsal is over though its clip may still be the one loaded.
   */
  val ending: Boolean
    get() = putBack?.isActive == true

  /**
   * A position read now is of the clip that is going, not the one that is coming.
   */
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
          val error = swap { player.loadClip(whole, span, turn = turn()) }
          if (error != null) return@withLock onFailed(error)
          this@Rehearsal.span = span
          forgetSeeks()
          player.play()
        }
      }
  }

  /**
   * Puts the whole clip back, paused at [at], and then [done]. The player is paused whatever ended the rehearsal: on
   * Android its wish to play outlasts the end of a clip and is taken on by the clip loaded next. The clip is loaded at
   * [at], so its first picture is that frame and not the video's first. The seek that follows is known to land on the
   * exact frame and to be reported, and [seeking] is told of it.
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
          val error = swap { player.loadClip(whole, startAt = at, turn = turn()) }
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
