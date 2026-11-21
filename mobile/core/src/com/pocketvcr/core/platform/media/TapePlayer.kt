package com.pocketvcr.core.platform.media

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.VideoRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

enum class TapePlayerPhase {
  Empty,
  Loading,
  Ready,
  Ended,
  Failed,
}

enum class TapeEdge {
  Start,
  End,
}

@Immutable
data class TapePlayerState(
  val phase: TapePlayerPhase = TapePlayerPhase.Empty,
  val playing: Boolean = false,
  val duration: Duration? = null,
  /** The signed picture search rate, or null when not searching. */
  val shuttleRate: Float? = null,
  val error: MediaError? = null,
)

@Immutable
sealed interface TapePlayerEvent {
  data object FirstFrameShown : TapePlayerEvent

  data class SeekCompleted(
    val position: Duration,
  ) : TapePlayerEvent

  data class Ended(
    val position: Duration,
  ) : TapePlayerEvent

  /** Picture search ran into an end of the tape. The picture holds there. */
  data class ShuttleReachedEdge(
    val edge: TapeEdge,
    val position: Duration,
  ) : TapePlayerEvent

  data class Failed(
    val error: MediaError,
  ) : TapePlayerEvent
}

/** The part of a video that a clip plays, in the video's own time. [to] is exclusive. */
@Immutable
data class ClipSpan(
  val from: Duration,
  val to: Duration,
)

/** A small picture of a clip taken at [at], in the video's own time. Whoever takes it closes it. */
class ClipFrame(
  val at: Duration,
  val thumbnail: Thumbnail,
) : AutoCloseable {
  override fun close() = thumbnail.close()
}

/**
 * Plays one tape with a [VhsLook]. It knows nothing of a VCR: stop, loading, winding and the
 * counter belong to the deck, which is built on this.
 *
 * The owner must [close] it. The picture is shown by `TapePicture`.
 */
interface TapePlayer : AutoCloseable {
  val state: StateFlow<TapePlayerState>
  val events: Flow<TapePlayerEvent>

  /** False where picture search cannot move the picture. [beginShuttle] then does nothing. */
  val supportsShuttle: Boolean

  /** The position, reported every [tick] in play and once per frame shown in picture search. */
  fun position(tick: Duration): Flow<Duration>

  /**
   * Where the playhead is now, exactly. [position] is floored to its tick while playing and gives no
   * last reading when playing stops, so what stopped is read from here.
   */
  fun currentPosition(): Duration

  /** Loads the tape's [parts], which are those that play, paused at its start. Returns null when it loaded. */
  suspend fun load(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    look: VhsLook,
  ): MediaError?

  /** Changes the look of the loaded video in place. Returns null when it applied. */
  suspend fun setLook(look: VhsLook): MediaError?

  /**
   * Moves where the crop of each loaded part in [crops] is cut from its video, from 0 to 1
   * ([com.pocketvcr.core.domain.tape.TapePart.cropAt]), in place. Returns null when it applied.
   */
  suspend fun setCrops(crops: Map<PartId, Float>): MediaError?

  /**
   * Crops what this player shows to the screen's [ratio], in place, or to nothing when it is null:
   * the ZOOM key. It is the television's and not the tape's, so it stays for whatever is loaded
   * next, and nothing but the picture on screen is cut. Returns null when it applied.
   */
  suspend fun setScreenCrop(ratio: PictureRatio?): MediaError?

  fun play()

  fun pause()

  fun seekTo(position: Duration)

  /** Steps the paused picture by [frames], backwards when negative. */
  fun stepFrames(frames: Int)

  /** Starts or changes picture search at a signed [rate]. Sound is muted while it runs. */
  fun beginShuttle(rate: Float)

  /** Leaves picture search for whichever of play and pause it was entered from. */
  fun endShuttle()

  /**
   * Loads one clip of [video] with no look, paused at [startAt] in the clip: the whole video, or
   * [span] of it when given. The trim screen's player holds the whole video while a trim is being
   * found, and loads the trimmed clip to rehearse it, so no tape look and no playback range is
   * needed (iOS cannot hold one, M0.6). The first picture shown is the one at [startAt], so a clip
   * put back at a place does not show its first frame on the way. Returns null when it loaded.
   */
  suspend fun loadClip(
    video: VideoRef,
    span: ClipSpan? = null,
    startAt: Duration = Duration.ZERO,
  ): MediaError?

  /** Enters scrubbing, where a moving finger may be shown frames that are near and not exact. */
  fun beginScrub()

  /** Leaves scrubbing and settles on the exact frame. */
  fun endScrub()

  /**
   * Small pictures of the video last given to [loadClip], one for each of [at] in order, each as
   * it is ready. A picture may be the key frame near its time. Nothing comes when no clip is
   * loaded, and a time that cannot be read is skipped. Collecting stops the work.
   */
  fun frames(
    at: List<Duration>,
    heightPx: Int,
  ): Flow<ClipFrame>

  /** Lets go of the loaded video. Another can be loaded afterwards. */
  fun unload()
}

fun interface TapePlayerFactory {
  /** A new player whose work runs in [scope]. Whoever asked for it closes it. */
  fun create(scope: CoroutineScope): TapePlayer
}
