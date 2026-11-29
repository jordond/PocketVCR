package com.pocketvcr.core.model.tape.prepare

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.TapePart

@Immutable
internal sealed interface PrepareProgress {
  /**
   * Waits behind another video being prepared, or an export that is running.
   */
  data object Waiting : PrepareProgress

  data class Downloading(
    val fraction: Float,
  ) : PrepareProgress

  data class Copying(
    val fraction: Float,
  ) : PrepareProgress

  data object Ready : PrepareProgress

  /**
   * Marks a part stopped before it was made, by the background cover's Cancel or by the system a second time
   * with nothing made ready since, and still on its tape. Only the queue says this. The part is held until
   * the app next comes to the front or the user asks for it, and its entry goes when it is taken up or needs
   * no copy any more.
   */
  data object Stopped : PrepareProgress

  /**
   * Leaves the part unmarked as ready and on its tape: the caller decides.
   */
  data class Failed(
    val reason: MediaError,
  ) : PrepareProgress
}

internal val PrepareProgress.fraction: Float?
  get() =
    when (this) {
      is PrepareProgress.Downloading -> this.fraction
      is PrepareProgress.Copying -> this.fraction
      PrepareProgress.Waiting, PrepareProgress.Ready, PrepareProgress.Stopped, is PrepareProgress.Failed -> null
    }

/**
 * Gives 1 once the video is ready, for a caller that counts a finished one.
 */
internal val PrepareProgress.fractionDone: Float?
  get() = if (this == PrepareProgress.Ready) 1f else fraction

internal val PrepareProgress.inFlight: Boolean
  get() =
    when (this) {
      PrepareProgress.Waiting, is PrepareProgress.Downloading, is PrepareProgress.Copying -> true
      PrepareProgress.Ready, PrepareProgress.Stopped, is PrepareProgress.Failed -> false
    }

/**
 * Holds for a part whose copy is not there to play: [inFlight], stopped and held, or failed. Such a part
 * does not count as ready whatever [TapePart.ready] says, since that is left set while a copy is made again
 * and after that failed.
 */
internal val PrepareProgress.unmade: Boolean
  get() = this != PrepareProgress.Ready
