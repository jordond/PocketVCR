package com.pocketvcr.core.model.tape.prepare

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration

internal sealed interface CopyOutcome {
  /**
   * [copy] is as long as the whole video, which now measures [length].
   */
  data class Prepared(
    val copy: VideoRef,
    val size: IntSize,
    val length: Duration,
  ) : CopyOutcome

  data class Failed(
    val reason: MediaError,
  ) : CopyOutcome
}

/**
 * Says whose background cover a copy asked for by name is made under.
 */
internal enum class CopyCover {
  // The queue's own, whose Cancel stops everything the queue is making.
  Queue,

  // One the asker holds, as an export does: the queue opens none, and only the asker leaving stops the copy.
  Askers,
}
