package com.pocketvcr.core.domain.export

import com.pocketvcr.core.model.export.ExportPreview
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.flow.Flow

internal interface PreviewExport {
  /**
   * Renders a picture of a copy of [included] for each of [texts], one at a time and in that order, and the video's
   * own thumbnail once for a frame that cannot be rendered, then completes. Each picture it gives is the collector's to
   * close. Cancelling the collection stops the render under way and closes a picture made after it.
   */
  fun previews(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    texts: List<OnScreenText>,
    watermark: Boolean,
  ): Flow<ExportPreview>

  /**
   * Loads a copy of [included] into [player] as it would be made with [text] and [leader].
   */
  suspend fun load(
    player: TapePlayer,
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
  ): MediaError?
}
