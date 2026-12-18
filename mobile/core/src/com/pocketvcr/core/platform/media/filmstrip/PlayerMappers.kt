package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.platform.media.TapeEdge
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.TapePlayerPhase
import com.pocketvcr.core.platform.media.TapePlayerState
import dev.jordond.filmstrip.player.PlaybackError
import dev.jordond.filmstrip.player.PlaybackEvent
import dev.jordond.filmstrip.player.PlaybackStatus
import dev.jordond.filmstrip.player.PlayerState
import dev.jordond.filmstrip.player.SetCompositionResult
import dev.jordond.filmstrip.player.ShuttleEdge
import dev.jordond.filmstrip.player.VideoPlayer
import kotlinx.coroutines.flow.first

internal suspend fun VideoPlayer.settledError(): PlaybackError? {
  val settled = state.first { it.status != PlaybackStatus.Idle && it.status != PlaybackStatus.Preparing }
  return (settled.status as? PlaybackStatus.Error)?.error
}

internal fun SetCompositionResult.toMediaError(): MediaError? =
  when (this) {
    is SetCompositionResult.Failure -> error.toMediaError()
    else -> null
  }

internal fun PlayerState.toTapePlayerState(): TapePlayerState {
  val status = status
  return TapePlayerState(
    phase =
      when (status) {
        PlaybackStatus.Idle, PlaybackStatus.Released -> TapePlayerPhase.Empty
        PlaybackStatus.Preparing -> TapePlayerPhase.Loading
        PlaybackStatus.Ready -> TapePlayerPhase.Ready
        PlaybackStatus.Ended -> TapePlayerPhase.Ended
        is PlaybackStatus.Error -> TapePlayerPhase.Failed
      },
    playing = isPlaying,
    duration = duration,
    shuttleRate = shuttleRate,
    error = (status as? PlaybackStatus.Error)?.error?.toMediaError(),
  )
}

internal fun PlaybackEvent.toTapePlayerEvent(): TapePlayerEvent? =
  when (this) {
    PlaybackEvent.FirstFrameRendered -> {
      TapePlayerEvent.FirstFrameShown
    }
    is PlaybackEvent.SeekCompleted -> {
      TapePlayerEvent.SeekCompleted(position)
    }
    is PlaybackEvent.Ended -> {
      TapePlayerEvent.Ended(finalPosition)
    }
    is PlaybackEvent.ShuttleReachedEdge -> {
      TapePlayerEvent.ShuttleReachedEdge(
        edge =
          when (edge) {
            ShuttleEdge.Start -> TapeEdge.Start
            ShuttleEdge.End -> TapeEdge.End
          },
        position = position,
      )
    }
    is PlaybackEvent.Failed -> {
      TapePlayerEvent.Failed(error.toMediaError())
    }
    else -> {
      null
    }
  }
