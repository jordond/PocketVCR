package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.ClipFrame
import com.pocketvcr.core.platform.media.ClipSpan
import com.pocketvcr.core.platform.media.TapeEdge
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.TapePlayerPhase
import com.pocketvcr.core.platform.media.TapePlayerState
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.motion.ReducedMotion
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.media.FrameResult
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
import dev.jordond.filmstrip.still.FrameRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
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
  prober: VideoProber,
  sizer: SourceSizer,
  reducedMotion: ReducedMotion,
  private val renderer: FrameRenderer,
  private val scope: CoroutineScope,
) : TapePlayer {
  private val mutableState = MutableStateFlow(TapePlayerState())
  private val mutableEvents = MutableSharedFlow<TapePlayerEvent>(extraBufferCapacity = EventBuffer)
  private val mutablePlayer = MutableStateFlow<VideoPlayer?>(null)
  private var relay: Job? = null

  /** The video last given to [loadClip], which [frames] reads whatever span is playing. */
  private var clip: MediaSource? = null
  private val layout = TapeLayout(compositions, sources, prober, sizer, reducedMotion)

  /** What `TapePicture` draws. Null until the first [load]. */
  val player: StateFlow<VideoPlayer?> = mutablePlayer.asStateFlow()

  override val state: StateFlow<TapePlayerState> = mutableState.asStateFlow()
  override val events: Flow<TapePlayerEvent> = mutableEvents.asSharedFlow()

  override val supportsShuttle: Boolean
    get() = mutablePlayer.value?.features?.supports(PlayerFeature.Shuttle) ?: false

  @OptIn(ExperimentalCoroutinesApi::class)
  override fun position(tick: Duration): Flow<Duration> =
    mutablePlayer.flatMapLatest { it?.positionFlow(tick) ?: flowOf(Duration.ZERO) }

  override fun currentPosition(): Duration = mutablePlayer.value?.currentPosition() ?: Duration.ZERO

  override suspend fun load(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    look: VhsLook,
  ): MediaError? {
    layout.load(parts, frame)?.let { return it }
    return show(layout.compose(look) ?: return MediaError.Unreadable)
  }

  override suspend fun loadClip(
    video: VideoRef,
    span: ClipSpan?,
    startAt: Duration,
  ): MediaError? {
    val source = sources.resolve(video) ?: return MediaError.Unreadable
    clip = source
    return show(compositions.clipOf(source, span), startAt)
  }

  override fun frames(
    at: List<Duration>,
    heightPx: Int,
  ): Flow<ClipFrame> {
    val source = clip ?: return emptyFlow()
    // The renderer documents one result for each time and no order, and a picture may land on a key frame near its time.
    val waiting = at.toMutableList()
    return renderer.frames(compositions.clipOf(source), at, heightPx).mapNotNull { result ->
      val landed = (result as? FrameResult.Success)?.presentationTime
      val asked = landed?.let { time -> waiting.minByOrNull { (it - time).absoluteValue } }
      asked?.let { waiting.remove(it) }
      (result.toThumbnailOutcome() as? ThumbnailOutcome.Made)?.let { made ->
        if (asked == null) made.thumbnail.close()
        asked?.let { ClipFrame(it, made.thumbnail) }
      }
    }
  }

  private suspend fun show(
    composition: Composition,
    startAt: Duration = Duration.ZERO,
  ): MediaError? {
    val existing = mutablePlayer.value
    if (existing != null) {
      return existing.setComposition(composition, startAt = startAt).toMediaError()
    }
    val created =
      previews.preview(
        composition,
        PlayerConfig(qualityPolicy = PreviewQualityPolicy.CapHeight(PreviewHeightPx)),
      )
    relay(created)
    mutablePlayer.value = created
    val settled = created.state.first { it.status != PlaybackStatus.Idle && it.status != PlaybackStatus.Preparing }
    val error = (settled.status as? PlaybackStatus.Error)?.error?.toMediaError()
    if (error == null && startAt > Duration.ZERO) created.seekTo(startAt)
    return error
  }

  override suspend fun setLook(look: VhsLook): MediaError? {
    val composition = layout.compose(look) ?: return null
    val current = mutablePlayer.value ?: return null
    return current.setComposition(composition).toMediaError()
  }

  override suspend fun setCrops(crops: Map<PartId, Float>): MediaError? {
    val composition = layout.slide(crops) ?: return null
    val current = mutablePlayer.value ?: return null
    return current.setComposition(composition).toMediaError()
  }

  override suspend fun setScreenCrop(ratio: PictureRatio?): MediaError? {
    val composition = layout.setScreenCrop(ratio) ?: return null
    val current = mutablePlayer.value ?: return null
    return current.setComposition(composition).toMediaError()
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

  override fun beginScrub() {
    mutablePlayer.value?.beginScrub()
  }

  override fun endScrub() {
    mutablePlayer.value?.endScrub()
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
    layout.clear()
    clip = null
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
