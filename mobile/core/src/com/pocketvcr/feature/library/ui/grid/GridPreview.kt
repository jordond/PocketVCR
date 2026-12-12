package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.media.VideoFormat
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration
import kotlin.time.Instant

internal enum class PreviewFrom {
  Tap,
  Selection,
  Browse,
}

/**
 * Holds one video in the preview sheet. [id] is null for a video the system picker brought that the
 * grid does not list. [length] and [shotAt] stay null until they are read, and [aspect] (width over
 * height, as the video shows) until the video is probed. [unplayable] is set once its probe or its load failed, and
 * [format] once the probe read how it is encoded.
 */
@Immutable
internal data class PreviewPick(
  val ref: VideoRef,
  val id: DeviceVideoId?,
  val length: Duration?,
  val shotAt: Instant?,
  val inCloud: Boolean = false,
  val aspect: Float? = null,
  val unplayable: Boolean = false,
  val format: VideoFormat? = null,
) {
  val playable: Boolean get() = !inCloud && !unplayable

  companion object {
    fun of(video: DeviceVideo) = PreviewPick(video.video, video.id, video.duration, video.recordedAt)
  }
}

/**
 * Holds the preview sheet: the [picks] in play order, the one [showing], and the name and sleeve the
 * new tape is made with. [opened] counts the sheets opened, so each starts with fields of its own.
 */
@Immutable
internal data class GridPreview(
  val picks: List<PreviewPick>,
  val from: PreviewFrom,
  val sleeve: Sleeve,
  val showing: Int = 0,
  val name: String = "",
  val playing: Boolean = true,
  val opened: Int = 0,
) {
  val shown: PreviewPick get() = picks[showing]

  val label: NewLabel get() = NewLabel(name.trim().ifBlank { null }, sleeve)

  // A selection always makes a tape, also of a video that is a tape already.
  val reusesTape: Boolean get() = picks.size == 1 && from != PreviewFrom.Selection
}
