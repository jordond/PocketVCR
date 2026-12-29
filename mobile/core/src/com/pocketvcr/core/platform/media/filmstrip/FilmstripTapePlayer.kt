package com.pocketvcr.core.platform.media.filmstrip

import co.touchlab.kermit.Logger
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.media.ClipFrame
import com.pocketvcr.core.platform.media.ClipSpan
import com.pocketvcr.core.platform.media.TapePlayer
import com.pocketvcr.core.platform.media.TapePlayerEvent
import com.pocketvcr.core.platform.media.TapePlayerState
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.motion.ReducedMotion
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.media.FrameResult
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.player.PlaybackError
import dev.jordond.filmstrip.player.PlaybackEvent
import dev.jordond.filmstrip.player.PlaybackStatus
import dev.jordond.filmstrip.player.PlayerConfig
import dev.jordond.filmstrip.player.PlayerFeature
import dev.jordond.filmstrip.player.PreviewFactory
import dev.jordond.filmstrip.player.PreviewQualityPolicy
import dev.jordond.filmstrip.player.SetCompositionResult
import dev.jordond.filmstrip.player.VideoPlayer
import dev.jordond.filmstrip.still.FrameRenderer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.time.Duration

// A VHS picture has about 240 lines, so a taller preview costs frame rate and shows nothing more.
private const val PreviewHeightPx = 480
private const val EventBuffer = 16

private val Log = Logger.withTag("TapePlayer")

internal class FilmstripTapePlayer(
  private val previews: PreviewFactory,
  private val compositions: CompositionFactory,
  private val sources: VideoSourceResolver,
  prober: VideoProber,
  sizer: SourceSizer,
  reducedMotion: ReducedMotion,
  private val renderer: FrameRenderer,
  private val exports: ExportLayouts,
  private val foreground: AppForeground,
  private val scope: CoroutineScope,
) : TapePlayer {
  private val mutableState = MutableStateFlow(TapePlayerState())
  private val mutableEvents = MutableSharedFlow<TapePlayerEvent>(extraBufferCapacity = EventBuffer)
  private val mutablePlayer = MutableStateFlow<VideoPlayer?>(null)
  private var relay: Job? = null
  private var shown: Composition? = null
  private var reviving: Job? = null
  private var playsOnceRevived = false
  private var placeOnceRevived: Duration? = null

  // Null when no search runs. A search asked for during a reload starts once the tape is back.
  private var shuttling: Float? = null

  // Where the load that is running starts. Until it is done the player still reads the place of the last one.
  private var opening: Opening? = null

  // The failure this load was already reloaded for. A second one is reported.
  private var recovered: PlaybackError? = null

  // Where [release] paused the tape, while it holds no player. Null while a player is held or nothing is loaded.
  private var releasedAt: Duration? = null

  // Whether the owner wants the videos let go of. A load under way lets go of them once it is done.
  private var releaseWanted = false
  private var restoring: Deferred<MediaError?>? = null
  private var playsOnceRestored = false

  // The player [relay] follows.
  private var relayed: VideoPlayer? = null

  // [frames] reads it whatever span is playing.
  private var clip: MediaSource? = null
  private var clipTurn = PictureTurn.None
  private val layout = TapeLayout(compositions, sources, prober, sizer, reducedMotion)

  val player: StateFlow<VideoPlayer?> = mutablePlayer.asStateFlow()

  override val state: StateFlow<TapePlayerState> = mutableState.asStateFlow()
  override val events: Flow<TapePlayerEvent> = mutableEvents.asSharedFlow()

  override val supportsShuttle: Boolean
    get() = mutablePlayer.value?.features?.supports(PlayerFeature.Shuttle) ?: false

  @OptIn(ExperimentalCoroutinesApi::class)
  override fun position(tick: Duration): Flow<Duration> =
    mutablePlayer.flatMapLatest { it?.positionFlow(tick) ?: flowOf(releasedAt ?: Duration.ZERO) }

  override val released: Boolean
    get() = releasedAt != null

  override fun currentPosition(): Duration = mutablePlayer.value?.currentPosition() ?: releasedAt ?: Duration.ZERO

  override suspend fun load(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    look: VhsLook,
  ): MediaError? {
    layout.load(parts, frame)?.let { return it }
    return show(layout.compose(look) ?: return MediaError.Unreadable)
  }

  override suspend fun loadCopy(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
  ): MediaError? {
    // A copy is laid by the export, so nothing an earlier load left can be changed or read under it.
    layout.clear()
    clip = null
    return when (val laid = exports.compose(parts, frame, from, look, text, watermark, leader)) {
      is LayoutOutcome.Composed -> show(laid.composition)
      is LayoutOutcome.Failed -> laid.error
    }
  }

  override suspend fun loadClip(
    video: VideoRef,
    span: ClipSpan?,
    startAt: Duration,
    turn: PictureTurn,
  ): MediaError? {
    val source = sources.resolve(video) ?: return MediaError.Unreadable
    clip = source
    clipTurn = turn
    return show(compositions.clipOf(source, span, turn), startAt)
  }

  override fun frames(
    at: List<Duration>,
    heightPx: Int,
  ): Flow<ClipFrame> {
    val source = clip ?: return emptyFlow()
    return flow {
      // The renderer promises one result per time in no order, and a picture may land on a key frame near its time.
      val waiting = at.toMutableList()
      val frames =
        renderer.frames(compositions.clipOf(source, turn = clipTurn), at, heightPx).mapNotNull { result ->
          val landed = (result as? FrameResult.Success)?.presentationTime
          val asked = landed?.let { time -> waiting.minByOrNull { (it - time).absoluteValue } }
          asked?.let { waiting.remove(it) }
          (result.toThumbnailOutcome() as? ThumbnailOutcome.Made)?.let { made ->
            if (asked == null) made.thumbnail.close()
            asked?.let { ClipFrame(it, made.thumbnail) }
          }
        }
      emitAll(frames)
    }
  }

  private suspend fun show(
    composition: Composition,
    startAt: Duration = Duration.ZERO,
  ): MediaError? {
    val mine = Opening(startAt)
    restoring?.cancel()
    restoring = null
    releasedAt = null
    placeOnceRevived = null
    playsOnceRestored = false
    shown = composition
    reviving?.cancel()
    recovered = null
    shuttling = null
    opening = mine
    try {
      return open(composition, startAt)
    } finally {
      if (opening === mine) {
        opening = null
        if (releaseWanted) letGo()
      }
    }
  }

  private suspend fun open(
    composition: Composition,
    startAt: Duration,
  ): MediaError? {
    val existing = mutablePlayer.value
    if (existing != null) {
      return errorAfterReload(existing, existing.setComposition(composition, startAt = startAt))
    }
    val created = previews.preview(composition, previewConfig())
    relay(created)
    mutablePlayer.value = created
    val failure = created.settledError()
    val error =
      if (failure != null && recover(created, failure)) recoveredError(created) else failure?.toMediaError()
    if (error == null && startAt > Duration.ZERO) created.seekTo(startAt)
    return error
  }

  override suspend fun setLook(look: VhsLook): MediaError? = recompose(layout.compose(look))

  override suspend fun setCrops(crops: Map<PartId, Float>): MediaError? = recompose(layout.slide(crops))

  override suspend fun setScreenCrop(ratio: PictureRatio?): MediaError? = recompose(layout.setScreenCrop(ratio))

  private suspend fun recompose(composition: Composition?): MediaError? {
    if (composition == null) return null
    val current = mutablePlayer.value
    if (current == null) {
      // A released tape takes the change when it is restored.
      if (releasedAt != null) shown = composition
      return null
    }
    shown = composition
    return errorAfterReload(current, current.setComposition(composition))
  }

  override fun play() {
    shuttling = null
    val current = mutablePlayer.value
    if (current == null) {
      playsOnceRestored = releasedAt != null
      return
    }
    when {
      reviving?.isActive == true -> {
        playsOnceRevived = true
      }
      current.state.value.status is PlaybackStatus.Error -> {
        recovered = null
        revive(current, plays = true)
      }
      else -> {
        recovered = null
        current.play()
      }
    }
  }

  /**
   * Loads what was shown again, once the app is shown: a player that failed does nothing when told to play, and a
   * decoder asked for from the background can be refused. What is asked of the player meanwhile is done once it is ready.
   */
  private fun revive(
    failed: VideoPlayer,
    plays: Boolean,
  ) {
    playsOnceRevived = plays
    // A tape being restored is reloaded where it was released.
    placeOnceRevived = opening?.startAt ?: releasedAt
    reviving?.cancel()
    reviving =
      scope.launch {
        try {
          foreground.showing.first { it }
          val composition = shown ?: return@launch
          val startAt = placeOnceRevived ?: failed.currentPosition()
          failed.setComposition(composition, startAt = startAt)
          if (failed.settledError() != null) return@launch
          placeOnceRevived?.let { if (it != startAt) failed.seekTo(it) }
          val rate = shuttling
          when {
            rate != null -> failed.beginShuttle(rate)
            playsOnceRevived -> failed.play()
          }
        } finally {
          if (reviving === coroutineContext[Job]) placeOnceRevived = null
        }
      }
  }

  /**
   * Reloads once after a failure that a new decoder can clear. False when the failure is to be reported. The player
   * gives the same failure as its state and as an event, so one already being handled is true again. A failure during a
   * search is reported, since the search ended with it and the deck has to stop.
   */
  private fun recover(
    failed: VideoPlayer,
    error: PlaybackError,
  ): Boolean {
    if (recovered === error) return true
    if (recovered != null || shuttling != null || !error.mayClearOnReload) return false
    recovered = error
    Log.w { "Loading the tape again after a failure: ${error.message}" }
    revive(failed, plays = failed.state.value.playWhenReady)
    return true
  }

  private suspend fun errorAfterReload(
    player: VideoPlayer,
    result: SetCompositionResult,
  ): MediaError? {
    if (result !is SetCompositionResult.Failure) return null
    return if (recover(player, result.error)) recoveredError(player) else result.error.toMediaError()
  }

  private suspend fun recoveredError(player: VideoPlayer): MediaError? {
    reviving?.join()
    return player.settledError()?.toMediaError()
  }

  override fun pause() {
    shuttling = null
    playsOnceRevived = false
    playsOnceRestored = false
    mutablePlayer.value?.pause()
  }

  override fun seekTo(position: Duration) {
    if (reviving?.isActive == true) placeOnceRevived = position
    if (releasedAt != null && mutablePlayer.value == null) releasedAt = position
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
    shuttling = rate
    mutablePlayer.value?.beginShuttle(rate)
  }

  override fun endShuttle() {
    shuttling = null
    mutablePlayer.value?.endShuttle()
  }

  override fun close() = unload()

  override fun release() {
    releaseWanted = true
    restoring?.cancel()
    restoring = null
    // A load under way sets up the player it uses, and lets go of it once it is done.
    if (opening == null) letGo()
  }

  private fun letGo() {
    val current = mutablePlayer.value ?: return
    if (shown == null) return
    val revives = reviving?.isActive == true
    // Kept with the place, so the tape comes back doing what the deck says unless it is paused meanwhile.
    playsOnceRestored = if (revives) playsOnceRevived else current.state.value.playWhenReady
    releasedAt = placeOnceRevived?.takeIf { revives } ?: current.currentPosition()
    relay?.cancel()
    relay = null
    reviving?.cancel()
    reviving = null
    placeOnceRevived = null
    recovered = null
    playsOnceRevived = false
    current.close()
    mutablePlayer.value = null
    mutableState.update { it.copy(playing = false, shuttleRate = null) }
  }

  /**
   * Runs one load of what was kept at a time: a second call waits for the first.
   */
  override suspend fun restore(): MediaError? {
    releaseWanted = false
    if (releasedAt == null) return null
    val job = restoring?.takeIf { it.isActive } ?: scope.async { reopen() }.also { restoring = it }
    return try {
      job.await()
    } catch (stopped: CancellationException) {
      // A release or a load stopped the restore. The caller's own cancellation goes on.
      currentCoroutineContext().ensureActive()
      null
    } finally {
      if (restoring === job && job.isCompleted) restoring = null
    }
  }

  /**
   * Makes a new player at the kept place and only then hands it to [position] and the picture, so neither reads the
   * start between. A failure a new decoder can clear is reloaded as [open] does, at the kept place. A play or a search
   * asked for meanwhile starts once the player is handed over.
   */
  private suspend fun reopen(): MediaError? {
    val composition = shown ?: return null.also { releasedAt = null }
    var unpublished: VideoPlayer? = null
    try {
      val created = previews.preview(composition, previewConfig()).also { unpublished = it }
      relay(created)
      val failure = created.settledError()
      val error =
        if (failure != null && recover(created, failure)) recoveredError(created) else failure?.toMediaError()
      val at = releasedAt ?: return null
      if (error == null && at > Duration.ZERO) created.seekTo(at)
      releasedAt = null
      mutablePlayer.value = created
      unpublished = null
      val rate = shuttling
      when {
        rate != null -> created.beginShuttle(rate)
        playsOnceRestored -> created.play()
      }
      playsOnceRestored = false
      // A look or a crop set meanwhile went to what was kept.
      val latest = shown?.takeIf { it !== composition } ?: return error
      return recompose(latest) ?: error
    } finally {
      unpublished?.let { stopped ->
        if (relayed === stopped) {
          relay?.cancel()
          relay = null
          relayed = null
        }
        stopped.close()
      }
    }
  }

  override fun unload() {
    restoring?.cancel()
    restoring = null
    releasedAt = null
    placeOnceRevived = null
    playsOnceRestored = false
    relay?.cancel()
    relay = null
    reviving?.cancel()
    reviving = null
    recovered = null
    shuttling = null
    opening = null
    shown = null
    layout.clear()
    clip = null
    mutablePlayer.value?.close()
    mutablePlayer.value = null
    mutableState.value = TapePlayerState()
  }

  private fun relay(player: VideoPlayer) {
    relay?.cancel()
    relayed = player
    relay =
      scope.launch {
        launch { player.state.collect { state -> mutableState.update { state.toTapePlayerState() } } }
        launch {
          player.events.collect { event ->
            if (event is PlaybackEvent.Failed && recover(player, event.error)) return@collect
            event.toTapePlayerEvent()?.let { mutableEvents.emit(it) }
          }
        }
      }
  }
}

private fun previewConfig() = PlayerConfig(qualityPolicy = PreviewQualityPolicy.CapHeight(PreviewHeightPx))

private class Opening(
  val startAt: Duration,
)
