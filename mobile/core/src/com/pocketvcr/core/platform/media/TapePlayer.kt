package com.pocketvcr.core.platform.media

import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

/**
 * Plays one tape. It knows nothing of a VCR: stop, loading, winding and the counter belong to the deck.
 * The owner must [close] it. Each [MediaError] it gives is null on success.
 */
internal interface TapePlayer : AutoCloseable {
  val state: StateFlow<TapePlayerState>
  val events: Flow<TapePlayerEvent>

  /**
   * False where picture search cannot move the picture, and [beginShuttle] then does nothing.
   */
  val supportsShuttle: Boolean

  /**
   * Emits every [tick] while playing and once per frame shown in picture search.
   */
  fun position(tick: Duration): Flow<Duration>

  /**
   * Reads the exact playhead. [position] floors to its tick and gives no last reading when playing stops.
   */
  fun currentPosition(): Duration

  /**
   * Loads [parts] paused at the tape's start.
   */
  suspend fun load(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    look: VhsLook,
  ): MediaError?

  /**
   * Loads [parts] as [TapeExporter.export] would write them. A copy that differs from the one loaded starts at its
   * start; the same copy stays where it is.
   */
  suspend fun loadCopy(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
  ): MediaError?

  suspend fun setLook(look: VhsLook): MediaError?

  /**
   * Moves the crop of each part in [crops] across its video, 0 to 1 as `TapePart.cropAt`, in place.
   */
  suspend fun setCrops(crops: Map<PartId, Float>): MediaError?

  /**
   * The ZOOM key. It belongs to the television, so it stays for whatever is loaded next.
   */
  suspend fun setScreenCrop(ratio: PictureRatio?): MediaError?

  fun play()

  fun pause()

  fun seekTo(position: Duration)

  fun stepFrames(frames: Int)

  /**
   * Starts or changes picture search at a signed [rate], with sound muted while it runs.
   */
  fun beginShuttle(rate: Float)

  /**
   * Returns to play or pause, whichever picture search was entered from.
   */
  fun endShuttle()

  /**
   * Loads [span] of [video], or all of it, with no look, paused at [startAt]. The first picture shown is
   * the one at [startAt], so a clip put back at a place does not flash its first frame. Takes no playback
   * range because iOS cannot hold one. [turn] turns the clip and the pictures [frames] gives of it.
   */
  suspend fun loadClip(
    video: VideoRef,
    span: ClipSpan? = null,
    startAt: Duration = Duration.ZERO,
    turn: PictureTurn = PictureTurn.None,
  ): MediaError?

  /**
   * Lets a moving finger be shown near frames, not exact ones, until [endScrub] settles on the exact frame.
   */
  fun beginScrub()

  fun endScrub()

  /**
   * Emits a small picture of the clip last given to [loadClip] for each of [at], in order, as each is
   * ready. A picture may be the key frame near its time. Emits nothing with no clip loaded and skips a
   * time that cannot be read. Cancelling the collection stops the work.
   */
  fun frames(
    at: List<Duration>,
    heightPx: Int,
  ): Flow<ClipFrame>

  fun unload()

  /**
   * True from [release] letting go of the videos until [restore] has them again.
   */
  val released: Boolean

  /**
   * Lets go of the player and the videos it reads while nothing shows the picture, keeping what is loaded, whether
   * it plays and where it is, which [currentPosition] and [position] go on giving. Does nothing with nothing loaded. A
   * load under way finishes first and lets go once it is done, and a [restore] under way is stopped. A load after it
   * takes the place of what was kept.
   */
  fun release()

  /**
   * Withdraws a [release] still waiting for a load, and loads what was let go of again where it was, with the look and
   * crops set since. It plays, searches or stays paused as it was released or as asked since. A call while one runs
   * waits for it. Returns null at once when nothing was released, and null when a release or a load stops it.
   */
  suspend fun restore(): MediaError?
}

internal fun interface TapePlayerFactory {
  /**
   * Runs the player's work in [scope]. The caller closes the player.
   */
  fun create(scope: CoroutineScope): TapePlayer
}
