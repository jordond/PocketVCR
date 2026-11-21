package com.pocketvcr.core.platform.media

import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.PlayedFile
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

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
  var parts: List<TapePart> = emptyList()
  var files: List<PlayedFile> = emptyList()
    private set
  var frame: PictureRatio? = null
    private set
  var look: VhsLook? = null
  var crops: Map<PartId, Float> = emptyMap()
    private set
  var screenCrop: PictureRatio? = null
    private set
  var closed = false
    private set
  val seeks = mutableListOf<Duration>()
  val steps = mutableListOf<Int>()

  /** Every clip loaded with [loadClip], in order. */
  val clips = mutableListOf<LoadedClip>()

  /** How many times scrubbing was entered, and whether it is on now. */
  var scrubs = 0
    private set
  var scrubbing = false
    private set

  /** The times each call to [frames] was asked for, and the times whose picture was closed. */
  val framesAsked = mutableListOf<List<Duration>>()
  val framesClosed = mutableListOf<Duration>()

  /** The times [frames] gives no picture for. */
  var framesMissing: Set<Duration> = emptySet()

  class LoadedClip(
    val video: VideoRef,
    val span: ClipSpan?,
    val startAt: Duration,
  )

  val positionNow: Duration
    get() = mutablePosition.value

  override val state: StateFlow<TapePlayerState> = mutableState
  override val events: Flow<TapePlayerEvent> = mutableEvents

  /** When set, [position] is floored to its tick of media time, as filmstrip's flow is. */
  var honoursTick = false

  override fun position(tick: Duration): Flow<Duration> =
    if (!honoursTick || tick <= Duration.ZERO) {
      mutablePosition
    } else {
      mutablePosition.map { (it.inWholeNanoseconds / tick.inWholeNanoseconds * tick.inWholeNanoseconds).nanoseconds }
    }

  override fun currentPosition(): Duration = mutablePosition.value

  override suspend fun load(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    look: VhsLook,
  ): MediaError? {
    delay(loadTime)
    loadError?.let { error ->
      mutableState.value = TapePlayerState(phase = TapePlayerPhase.Failed, error = error)
      return error
    }
    this.video = parts.firstOrNull()?.part?.video
    this.parts = parts.map { it.part }
    this.files = parts.map { it.file }
    this.frame = frame
    this.look = look
    mutablePosition.value = Duration.ZERO
    mutableState.value = TapePlayerState(phase = TapePlayerPhase.Ready, duration = duration)
    return null
  }

  override suspend fun setLook(look: VhsLook): MediaError? {
    this.look = look
    return null
  }

  override suspend fun setCrops(crops: Map<PartId, Float>): MediaError? {
    this.crops = crops
    return null
  }

  override suspend fun setScreenCrop(ratio: PictureRatio?): MediaError? {
    screenCrop = ratio
    return null
  }

  override fun play() = mutableState.update { it.copy(playing = true, shuttleRate = null) }

  override fun pause() = mutableState.update { it.copy(playing = false, shuttleRate = null) }

  override fun seekTo(position: Duration) {
    seeks += position
    mutablePosition.value = position
    if (deferSeeks) outstanding += position else mutableEvents.tryEmit(TapePlayerEvent.SeekCompleted(position))
  }

  /** When set, a seek completes only when the test says so, as [completeSeek] does. */
  var deferSeeks = false

  private val outstanding = mutableListOf<Duration>()

  /** Completes the oldest seek that is waiting, at [landedAt] when given and else where it was asked to go. */
  fun completeSeek(landedAt: Duration? = null) {
    val asked = outstanding.removeFirst()
    mutableEvents.tryEmit(TapePlayerEvent.SeekCompleted(landedAt ?: asked))
  }

  override suspend fun loadClip(
    video: VideoRef,
    span: ClipSpan?,
    startAt: Duration,
  ): MediaError? {
    delay(loadTime)
    loadError?.let { error ->
      mutableState.value = TapePlayerState(phase = TapePlayerPhase.Failed, error = error)
      return error
    }
    this.video = video
    clips += LoadedClip(video, span, startAt)
    mutablePosition.value = startAt
    // As on Android, where the player that is rebuilt for a clip takes on the wish to play of the one before it.
    mutableState.value =
      TapePlayerState(
        phase = TapePlayerPhase.Ready,
        duration = span?.let { it.to - it.from } ?: duration,
        playing = mutableState.value.playing,
      )
    return null
  }

  override fun beginScrub() {
    scrubs++
    scrubbing = true
  }

  /** How many times scrubbing was ended, whether or not it was on. */
  var scrubEnds = 0
    private set

  override fun endScrub() {
    scrubEnds++
    scrubbing = false
  }

  override fun frames(
    at: List<Duration>,
    heightPx: Int,
  ): Flow<ClipFrame> {
    framesAsked += at
    return at
      .filter { it !in framesMissing }
      .asFlow()
      .map { time -> ClipFrame(time, Thumbnail(BlankImageBitmap()) { framesClosed += time }) }
  }

  override fun stepFrames(frames: Int) {
    steps += frames
    mutablePosition.value =
      (mutablePosition.value + (frames.seconds / TapeLimits.FramesPerSecond)).coerceAtLeast(Duration.ZERO)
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
