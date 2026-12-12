package com.pocketvcr.feature.library.ui.grid

import co.touchlab.kermit.Logger
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.TapePlayerFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val Log = Logger.withTag("GridPreviewPlayer")

/**
 * Plays the preview sheet's picks one at a time in one [TapePlayer], made when the sheet opens and
 * closed with it. A pick only in iCloud, or one that will not play, is never loaded: the sheet shows
 * why, and a run of picks plays past it. [failed] hears of the shown pick failing to load or to play.
 */
internal class GridPreviewPlayer(
  private val players: TapePlayerFactory,
  private val scope: CoroutineScope,
  private val preview: () -> GridPreview?,
  private val update: ((GridPreview) -> GridPreview) -> Unit,
  private val failed: (VideoRef, MediaError) -> Unit,
) {
  private val held = MutableStateFlow<TapePlayer?>(null)
  val player: StateFlow<TapePlayer?> = held

  private val at = MutableStateFlow(Duration.ZERO)

  /**
   * Gives the place in the shown pick, every [Tick] while it plays.
   */
  val position: StateFlow<Duration> = at

  private var watching: Job? = null
  private var loading: Job? = null
  private var loaded = false
  private var ended = false

  /**
   * Loads pick [index] at [startAt] and plays it when the sheet is playing.
   */
  fun show(
    index: Int,
    startAt: Duration = Duration.ZERO,
  ) {
    val pick = preview()?.picks?.getOrNull(index) ?: return
    val player = held.value ?: start()
    loading?.cancel()
    loaded = false
    ended = false
    at.value = startAt
    if (!pick.playable) {
      player.pause()
      player.unload()
      update { it.copy(playing = false) }
      return
    }
    loading =
      scope.launch {
        val error = player.loadClip(pick.ref, startAt = startAt)
        if (error != null) {
          Log.w { "Could not load a pick to preview: $error" }
          update { it.copy(playing = false) }
          failed(pick.ref, error)
          return@launch
        }
        loaded = true
        if (preview()?.playing == true) player.play()
      }
  }

  /**
   * Plays from where the picture is. At the end of the last pick it starts again from the first one
   * that can play.
   */
  fun play() {
    val current = preview() ?: return
    val first = current.picks.indexOfFirst { it.playable }
    when {
      first < 0 -> update { it.copy(playing = false) }
      ended && loaded && first == current.showing -> replay()
      ended -> restartAt(first)
      !current.shown.playable -> restartAt(nextPlayable(current) ?: first)
      loaded -> held.value?.play()
      // A pick that failed to load is tried again.
      loading?.isActive != true -> show(current.showing)
    }
  }

  fun pause() {
    held.value?.pause()
  }

  fun seek(to: Duration) {
    if (!loaded) return
    ended = false
    at.value = to
    held.value?.seekTo(to)
  }

  fun close() {
    watching?.cancel()
    loading?.cancel()
    watching = null
    loading = null
    loaded = false
    ended = false
    held.value?.close()
    held.value = null
    at.value = Duration.ZERO
  }

  private fun start(): TapePlayer {
    val player = players.create(scope)
    held.value = player
    watching =
      scope.launch {
        launch { player.position(Tick).collect { at.value = it } }
        player.events.collect { event ->
          // An end the last clip reported as the next one loads is not the next one's.
          if (event is TapePlayerEvent.Ended && loaded) ended()
          if (event is TapePlayerEvent.Failed) {
            Log.w { "The preview stopped: ${event.error}" }
            update { it.copy(playing = false) }
            preview()?.shown?.let { failed(it.ref, event.error) }
          }
        }
      }
    return player
  }

  private fun ended() {
    val current = preview() ?: return
    val next = nextPlayable(current)
    if (next == null) {
      // Paused at the end, so the seek of a replay does not start it before Play asks.
      ended = true
      held.value?.pause()
      update { it.copy(playing = false) }
    } else {
      restartAt(next)
    }
  }

  // The same clip stays loaded at its end, so it is wound back rather than loaded again.
  private fun replay() {
    val player = held.value ?: return
    ended = false
    at.value = Duration.ZERO
    player.seekTo(Duration.ZERO)
    player.play()
  }

  private fun restartAt(index: Int) {
    update { it.copy(showing = index, playing = true) }
    show(index)
  }

  private fun nextPlayable(preview: GridPreview): Int? =
    (preview.showing + 1 until preview.picks.size).firstOrNull { preview.picks[it].playable }

  private companion object {
    val Tick = 250.milliseconds
  }
}
