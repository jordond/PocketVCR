package com.pocketvcr.feature.export.ui

import com.pocketvcr.core.domain.export.PreviewExport
import com.pocketvcr.core.model.membership.watermarked
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.feature.export.ui.ExportModel.State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Plays the copy in the preview's frame as the options would make it. It plays from the start each time and goes
 * back to the still picture when it is stopped or runs out. The still stays over the video until the video moves, so
 * the frame never shows the player's empty surface.
 */
internal class ExportPreviewPlayer(
  private val previews: PreviewExport,
  players: TapePlayerFactory,
  private val scope: CoroutineScope,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
  private val onFailed: () -> Unit,
) {
  val player: TapePlayer = players.create(scope)
  private var starting: Job? = null

  private val wanted: Boolean
    get() = state.value.previewPlaying || starting?.isActive == true

  init {
    scope.launch {
      player.events.collect { event ->
        if (event is TapePlayerEvent.Ended || event is TapePlayerEvent.Failed) stop()
        if (event is TapePlayerEvent.Failed) onFailed()
      }
    }
  }

  fun toggle() = if (wanted) stop() else start()

  /**
   * Plays from the start with the options as they are now, if it was playing.
   */
  fun restart() {
    if (wanted) start()
  }

  private fun start() {
    val current = state.value
    val tape = current.tape ?: return
    val look = current.copyLook ?: return
    starting?.cancel()
    starting =
      scope.launch {
        val text = current.text.toOnScreenText(tape, current.ownText)
        updateState { it.copy(previewShown = false) }
        val error =
          previews.load(player, tape, current.included, look, text, current.standing.watermarked, current.leader)
        if (error == null) player.play()
        updateState { it.copy(previewPlaying = error == null) }
        if (error != null) {
          onFailed()
          return@launch
        }
        player.position(Tick).first { it > Duration.ZERO }
        updateState { it.copy(previewShown = true) }
      }
  }

  fun stop() {
    starting?.cancel()
    starting = null
    if (!state.value.previewPlaying) return
    player.pause()
    // The same options make the same copy, which the player keeps where it stopped: wind it back for the next play.
    player.seekTo(Duration.ZERO)
    updateState { it.copy(previewPlaying = false, previewShown = false) }
  }

  /**
   * Lets go of the videos, which the copy is about to read.
   */
  fun release() {
    stop()
    player.unload()
  }

  fun close() = player.close()

  private companion object {
    val Tick = 30.milliseconds
  }
}
