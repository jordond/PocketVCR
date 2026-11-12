package app.bekindrewind.core.platform.media

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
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

/**
 * Plays one video with a [VhsLook]. It knows nothing of a VCR: stop, loading, winding and the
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

  /** Loads [video] paused at its start. Returns null when it loaded. */
  suspend fun load(
    video: VideoRef,
    look: VhsLook,
  ): MediaError?

  /** Changes the look of the loaded video in place. Returns null when it applied. */
  suspend fun setLook(look: VhsLook): MediaError?

  fun play()

  fun pause()

  fun seekTo(position: Duration)

  /** Steps the paused picture by [frames], backwards when negative. */
  fun stepFrames(frames: Int)

  /** Starts or changes picture search at a signed [rate]. Sound is muted while it runs. */
  fun beginShuttle(rate: Float)

  /** Leaves picture search for whichever of play and pause it was entered from. */
  fun endShuttle()

  /** Lets go of the loaded video. Another can be loaded afterwards. */
  fun unload()
}

fun interface TapePlayerFactory {
  /** A new player whose work runs in [scope]. Whoever asked for it closes it. */
  fun create(scope: CoroutineScope): TapePlayer
}
