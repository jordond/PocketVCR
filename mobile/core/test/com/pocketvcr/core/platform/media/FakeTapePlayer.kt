package com.pocketvcr.core.platform.media

import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.play.PlayedFile
import com.pocketvcr.core.model.tape.video.VideoRef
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
 * No picture and no clock: a test moves the tape with [moveTo] and [emit].
 */
internal class FakeTapePlayer(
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

  val clips = mutableListOf<LoadedClip>()

  var scrubs = 0
    private set
  var scrubbing = false
    private set

  /**
   * Also the times whose picture was closed.
   */
  val framesAsked = mutableListOf<List<Duration>>()
  val framesClosed = mutableListOf<Duration>()

  var framesMissing: Set<Duration> = emptySet()

  class LoadedClip(
    val video: VideoRef,
    val span: ClipSpan?,
    val startAt: Duration,
    val turn: PictureTurn = PictureTurn.None,
  )

  val positionNow: Duration
    get() = mutablePosition.value

  override val state: StateFlow<TapePlayerState> = mutableState
  override val events: Flow<TapePlayerEvent> = mutableEvents

  /**
   * Floors [position] to its tick of media time, as filmstrip's flow is.
   */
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
    released = false
    this.video = parts.firstOrNull()?.part?.video
    this.parts = parts.map { it.part }
    this.files = parts.map { it.file }
    this.frame = frame
    this.look = look
    mutablePosition.value = Duration.ZERO
    mutableState.value = TapePlayerState(phase = TapePlayerPhase.Ready, duration = duration)
    letGo()
    return null
  }

  var copies = 0
    private set

  override suspend fun loadCopy(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
  ): MediaError? {
    copies++
    return load(parts, frame, look)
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

  var pauses = 0
    private set

  override fun pause() {
    pauses++
    playsOnceRestored = false
    mutableState.update { it.copy(playing = false, shuttleRate = null) }
  }

  override fun seekTo(position: Duration) {
    seeks += position
    mutablePosition.value = position
    if (deferSeeks) outstanding += position else mutableEvents.tryEmit(TapePlayerEvent.SeekCompleted(position))
  }

  /**
   * Holds each seek until [completeSeek].
   */
  var deferSeeks = false

  private val outstanding = mutableListOf<Duration>()

  /**
   * Lands at [landedAt] when given, else where the seek asked to go.
   */
  fun completeSeek(landedAt: Duration? = null) {
    val asked = outstanding.removeFirst()
    mutableEvents.tryEmit(TapePlayerEvent.SeekCompleted(landedAt ?: asked))
  }

  override suspend fun loadClip(
    video: VideoRef,
    span: ClipSpan?,
    startAt: Duration,
    turn: PictureTurn,
  ): MediaError? {
    delay(loadTime)
    loadError?.let { error ->
      mutableState.value = TapePlayerState(phase = TapePlayerPhase.Failed, error = error)
      return error
    }
    released = false
    this.video = video
    clips += LoadedClip(video, span, startAt, turn)
    mutablePosition.value = startAt
    // As on Android, where the player that is rebuilt for a clip takes on the wish to play of the one before it.
    mutableState.value =
      TapePlayerState(
        phase = TapePlayerPhase.Ready,
        duration = span?.let { it.to - it.from } ?: duration,
        playing = mutableState.value.playing,
      )
    letGo()
    return null
  }

  override fun beginScrub() {
    scrubs++
    scrubbing = true
  }

  /**
   * Counts whether or not scrubbing was on.
   */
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
      .map { time -> ClipFrame(time, VideoThumbnail(BlankImageBitmap()) { framesClosed += time }) }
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
    released = false
    mutableState.value = TapePlayerState()
  }

  /**
   * True from [release] until [restore] or another load.
   */
  override var released = false
    private set

  /**
   * What [restore] gives once it has the videos again.
   */
  var restoreError: MediaError? = null

  /**
   * Count the calls, whether or not anything was loaded.
   */
  var releases = 0
    private set
  var restores = 0
    private set

  private var releaseWanted = false
  private var playsOnceRestored = false

  override fun release() {
    releases++
    releaseWanted = true
    letGo()
  }

  private fun letGo() {
    if (video == null || !releaseWanted) return
    playsOnceRestored = state.value.playing
    mutableState.update { it.copy(playing = false, shuttleRate = null) }
    released = true
  }

  override suspend fun restore(): MediaError? {
    restores++
    releaseWanted = false
    if (!released) return null
    released = false
    mutableState.update { it.copy(playing = playsOnceRestored) }
    return restoreError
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
