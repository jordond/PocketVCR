package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.TapeEdge
import app.bekindrewind.core.platform.media.TapePlayer
import app.bekindrewind.core.platform.media.TapePlayerEvent
import app.bekindrewind.core.platform.media.TapePlayerPhase
import app.bekindrewind.core.platform.media.TapePlayerState
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.player.PlaybackEvent
import dev.jordond.filmstrip.player.PlaybackStatus
import dev.jordond.filmstrip.player.PlayerConfig
import dev.jordond.filmstrip.player.PlayerFeature
import dev.jordond.filmstrip.player.PlayerState
import dev.jordond.filmstrip.player.PreviewFactory
import dev.jordond.filmstrip.player.PreviewQualityPolicy
import dev.jordond.filmstrip.player.SetCompositionResult
import dev.jordond.filmstrip.player.ShuttleEdge
import dev.jordond.filmstrip.player.VideoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration

/**
 * A VHS picture has about 240 lines, so a preview taller than this costs frame rate and shows
 * nothing more.
 */
private const val PreviewHeightPx = 480
private const val EventBuffer = 16

internal class FilmstripTapePlayer(
  private val previews: PreviewFactory,
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
  private val scope: CoroutineScope,
) : TapePlayer {
  private val mutableState = MutableStateFlow(TapePlayerState())
  private val mutableEvents = MutableSharedFlow<TapePlayerEvent>(extraBufferCapacity = EventBuffer)
  private val mutablePlayer = MutableStateFlow<VideoPlayer?>(null)
  private var relay: Job? = null
  private var loaded: MediaSource? = null

  /** What `TapePicture` draws. Null until the first [load]. */
  val player: StateFlow<VideoPlayer?> = mutablePlayer.asStateFlow()

  override val state: StateFlow<TapePlayerState> = mutableState.asStateFlow()
  override val events: Flow<TapePlayerEvent> = mutableEvents.asSharedFlow()

  override val supportsShuttle: Boolean
    get() = mutablePlayer.value?.features?.supports(PlayerFeature.Shuttle) ?: false

  @OptIn(ExperimentalCoroutinesApi::class)
  override fun position(tick: Duration): Flow<Duration> =
    mutablePlayer.flatMapLatest { it?.positionFlow(tick) ?: flowOf(Duration.ZERO) }

  override suspend fun load(
    video: VideoRef,
    look: VhsLook,
  ): MediaError? {
    val source = sources.resolve(video)
    loaded = source
    if (source == null) return MediaError.Unreadable
    val composition = compositions.create(source, look)
    val existing = mutablePlayer.value
    if (existing != null) {
      return existing.setComposition(composition, startAt = Duration.ZERO).toMediaError()
    }
    val created =
      previews.preview(
        composition,
        PlayerConfig(qualityPolicy = PreviewQualityPolicy.CapHeight(PreviewHeightPx)),
      )
    relay(created)
    mutablePlayer.value = created
    val settled = created.state.first { it.status != PlaybackStatus.Idle && it.status != PlaybackStatus.Preparing }
    return (settled.status as? PlaybackStatus.Error)?.error?.toMediaError()
  }

  override suspend fun setLook(look: VhsLook): MediaError? {
    val source = loaded ?: return null
    val current = mutablePlayer.value ?: return null
    return current.setComposition(compositions.create(source, look)).toMediaError()
  }

  override fun play() {
    mutablePlayer.value?.play()
  }

  override fun pause() {
    mutablePlayer.value?.pause()
  }

  override fun seekTo(position: Duration) {
    mutablePlayer.value?.seekTo(position)
  }

  override fun stepFrames(frames: Int) {
    mutablePlayer.value?.stepFrames(frames)
  }

  override fun beginShuttle(rate: Float) {
    mutablePlayer.value?.beginShuttle(rate)
  }

  override fun endShuttle() {
    mutablePlayer.value?.endShuttle()
  }

  override fun close() = unload()

  override fun unload() {
    relay?.cancel()
    relay = null
    loaded = null
    mutablePlayer.value?.close()
    mutablePlayer.value = null
    mutableState.value = TapePlayerState()
  }

  private fun relay(player: VideoPlayer) {
    relay?.cancel()
    relay =
      scope.launch {
        launch { player.state.collect { state -> mutableState.update { state.toTapePlayerState() } } }
        launch { player.events.mapNotNull { it.toTapePlayerEvent() }.collect(mutableEvents::emit) }
      }
  }
}

private fun SetCompositionResult.toMediaError(): MediaError? =
  when (this) {
    is SetCompositionResult.Failure -> error.toMediaError()
    else -> null
  }

private fun PlayerState.toTapePlayerState(): TapePlayerState {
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

private fun PlaybackEvent.toTapePlayerEvent(): TapePlayerEvent? =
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
