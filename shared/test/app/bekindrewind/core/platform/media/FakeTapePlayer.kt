package app.bekindrewind.core.platform.media

import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration

/**
 * A player with no picture and no clock. A test moves the tape with [moveTo] and [emit], and reads
 * what the code under test asked for from [state], [look] and [positionNow].
 */
class FakeTapePlayer(
  override val supportsShuttle: Boolean = true,
  private val duration: Duration = Duration.ZERO,
) : TapePlayer {
  private val mutableState = MutableStateFlow(TapePlayerState())
  private val mutableEvents = MutableSharedFlow<TapePlayerEvent>(extraBufferCapacity = EventBuffer)
  private val mutablePosition = MutableStateFlow(Duration.ZERO)
  private var playingBeforeShuttle = false

  var loadError: MediaError? = null
  var loadTime: Duration = Duration.ZERO
  var video: VideoRef? = null
    private set
  var look: VhsLook? = null
    private set
  var closed = false
    private set
  val seeks = mutableListOf<Duration>()
  val steps = mutableListOf<Int>()

  val positionNow: Duration
    get() = mutablePosition.value

  override val state: StateFlow<TapePlayerState> = mutableState
  override val events: Flow<TapePlayerEvent> = mutableEvents

  override fun position(tick: Duration): Flow<Duration> = mutablePosition

  override suspend fun load(
    video: VideoRef,
    look: VhsLook,
  ): MediaError? {
    delay(loadTime)
    loadError?.let { error ->
      mutableState.value = TapePlayerState(phase = TapePlayerPhase.Failed, error = error)
      return error
    }
    this.video = video
    this.look = look
    mutablePosition.value = Duration.ZERO
    mutableState.value = TapePlayerState(phase = TapePlayerPhase.Ready, duration = duration)
    return null
  }

  override suspend fun setLook(look: VhsLook): MediaError? {
    this.look = look
    return null
  }

  override fun play() = mutableState.update { it.copy(playing = true, shuttleRate = null) }

  override fun pause() = mutableState.update { it.copy(playing = false, shuttleRate = null) }

  override fun seekTo(position: Duration) {
    seeks += position
    mutablePosition.value = position
    mutableEvents.tryEmit(TapePlayerEvent.SeekCompleted(position))
  }

  override fun stepFrames(frames: Int) {
    steps += frames
    mutableState.update { it.copy(playing = false, shuttleRate = null) }
  }

  override fun beginShuttle(rate: Float) {
    if (!supportsShuttle) return
    mutableState.update {
      if (it.shuttleRate == null) playingBeforeShuttle = it.playing
      it.copy(playing = false, shuttleRate = rate)
    }
  }

  override fun endShuttle() =
    mutableState.update {
      if (it.shuttleRate == null) it else it.copy(playing = playingBeforeShuttle, shuttleRate = null)
    }

  override fun unload() {
    video = null
    mutableState.value = TapePlayerState()
  }

  override fun close() {
    closed = true
    unload()
  }

  fun moveTo(position: Duration) {
    mutablePosition.value = position
  }

  fun emit(event: TapePlayerEvent) {
    mutableEvents.tryEmit(event)
  }

  private companion object {
    const val EventBuffer = 16
  }
}
