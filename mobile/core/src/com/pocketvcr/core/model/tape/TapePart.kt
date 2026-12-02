package com.pocketvcr.core.model.tape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Stores a trim on the part and never in the video, so the same video can be cut differently on another tape.
 */
@Immutable
internal data class TapePart(
  val id: PartId,
  val video: VideoRef,
  val sourceLength: Duration,
  // Null for the start.
  val from: Duration?,
  // Exclusive, and null for the end.
  val to: Duration?,
  val recordedAt: Instant?,
  val ready: Boolean,
  // Read when the video was added, and null when it was not known then.
  val displaySize: IntSize? = null,
  /**
   * Places a cropped picture along whichever way the crop leaves some of the video over: from 0, its left
   * or top edge, to 1, its right or bottom. Belongs to the video on this tape, as a trim does.
   */
  val cropAt: Float = CropCentre,
  val turn: PictureTurn = PictureTurn.None,
  /**
   * Cuts the picture this many times closer, from [NoZoom], all of it, to [MostZoom]. A zoom leaves some
   * of the video over both ways, and [cropAcross] places the cut the way [cropAt] does not.
   */
  val zoom: Float = NoZoom,
  val cropAcross: Float = CropCentre,
) {
  init {
    require(cropAt in 0f..1f) { "cropAt is $cropAt, outside 0 to 1" }
    require(cropAcross in 0f..1f) { "cropAcross is $cropAcross, outside 0 to 1" }
    require(zoom in NoZoom..MostZoom) { "zoom is $zoom, outside $NoZoom to $MostZoom" }
  }

  val zoomed: Boolean
    get() = zoom > NoZoom

  /**
   * Stays on the frame grid even for an untrimmed end, so the counter agrees with the clips the player lays
   * on it. Never negative: a stored in point can lie past the end of a video measured again and found
   * shorter, since the stored trim is not rewritten.
   */
  val length: Duration
    get() = ((to ?: FrameGrid.floor(sourceLength)) - (from ?: Duration.ZERO)).coerceAtLeast(Duration.ZERO)

  val trimmed: Boolean
    get() = from != null || to != null

  /**
   * Gives the size the video is seen at once it is turned, where [displaySize] is the video's own.
   */
  val pictureSize: IntSize?
    get() = displaySize?.let(turn::of)
}

internal const val CropCentre = 0.5f

internal const val NoZoom = 1f

internal const val MostZoom = 3f

internal fun wholeVideo(
  id: PartId,
  video: VideoRef,
  length: Duration,
  recordedAt: Instant? = null,
  ready: Boolean = true,
  displaySize: IntSize? = null,
): TapePart =
  TapePart(id, video, length, from = null, to = null, recordedAt = recordedAt, ready = ready, displaySize = displaySize)
