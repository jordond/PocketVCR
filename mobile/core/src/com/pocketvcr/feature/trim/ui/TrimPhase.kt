package com.pocketvcr.feature.trim.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.platform.media.MediaError
import kotlin.time.Duration

/** Where the screen is in getting a video ready to be moved about in. */
@Immutable
internal sealed interface Phase {
  data object Opening : Phase

  /** The video's copy is being made, which a trim is cut from. A null [fraction] is not known yet. */
  data class Preparing(
    val fraction: Float?,
    val stage: Stage = Stage.Copy,
  ) : Phase

  data object Ready : Phase

  /** The video is not ready yet, or is gone from this phone: it cannot be trimmed. */
  data class Unavailable(
    val reason: Why,
  ) : Phase {
    enum class Why { Gone, NotReady }
  }

  /** The video is under the shortest part, so the whole of it plays. */
  data class TooShort(
    val seconds: Int,
  ) : Phase

  data class Failed(
    val error: MediaError?,
  ) : Phase
}

/** What making the copy is doing, which goes from getting the video from iCloud to copying it, and not back. */
internal enum class Stage { Download, Copy }

/**
 * The phase after a step of making the copy: [fraction] is never taken back within a [stage], which
 * is null for a step that is only waiting and says nothing of it. It starts again only when the
 * download gives way to the copy, and a download after the copy has made progress is ignored. Any
 * phase but the one waiting for the copy stays.
 */
internal fun Phase.preparedTo(
  stage: Stage?,
  fraction: Float?,
): Phase {
  if (this != Phase.Opening && this !is Phase.Preparing) return this
  val before = this as? Phase.Preparing
  val now = stage ?: before?.stage ?: Stage.Copy
  return when {
    before == null || now.ordinal > before.stage.ordinal -> Phase.Preparing(fraction, now)
    now.ordinal < before.stage.ordinal -> if (before.fraction == null) Phase.Preparing(fraction, now) else this
    else -> Phase.Preparing(listOfNotNull(before.fraction, fraction).maxOrNull(), now)
  }
}

/** Something that just happened, which the status line says until the next thing does. */
internal enum class Notice {
  FromPlayer,
  Paused,
  Minimum,
  VideoEnd,
}

/** What the one status line says. */
internal enum class Status {
  Whole,
  StartSet,
  Both,
  CloseUp,
  Paused,
  Previewing,
  Minimum,
  VideoEnd,
  FromPlayer,
  Unfit,
}

/** A small picture along the close-up, taken at [at] in the video. */
@Immutable
internal class CloseUpFrame(
  val at: Duration,
  val image: ImageBitmap,
)
