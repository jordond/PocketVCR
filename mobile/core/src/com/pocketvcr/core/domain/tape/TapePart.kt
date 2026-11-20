package com.pocketvcr.core.domain.tape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Instant

@JvmInline
@Serializable
value class PartId(
  val value: String,
)

/**
 * One video on a tape, and the part of it that is on the tape. A trim is stored here and
 * never in the video, so the same video can be cut differently on another tape.
 */
@Immutable
data class TapePart(
  val id: PartId,
  val video: VideoRef,
  /** The whole video, as probed. */
  val sourceLength: Duration,
  /** The in point, null for the start. */
  val from: Duration?,
  /** The out point, exclusive, null for the end. */
  val to: Duration?,
  val recordedAt: Instant?,
  /** Prepared: downloaded, readable and copied. */
  val ready: Boolean,
  /** The picture as it is shown, read when the video was added, null when it was not known then. */
  val displaySize: IntSize? = null,
  /**
   * Where a cropped picture is cut from the video, along whichever way the crop leaves some of it
   * over: from 0, its left or top edge, to 1, its right or bottom. It is the video's on
   * this tape, as a trim is.
   */
  val cropAt: Float = CropCentre,
) {
  init {
    require(cropAt in 0f..1f) { "cropAt is $cropAt, outside 0 to 1" }
  }

  /**
   * On the frame grid even for an untrimmed end, so the counter agrees with the clips the player
   * lays on it. Never less than nothing: a stored in point can lie past the end of a video that was
   * measured again and found shorter, since the stored trim is not rewritten.
   */
  val length: Duration
    get() = ((to ?: FrameGrid.floor(sourceLength)) - (from ?: Duration.ZERO)).coerceAtLeast(Duration.ZERO)

  val trimmed: Boolean
    get() = from != null || to != null
}

/** A crop cut from the middle of the video, which is where every crop starts. */
const val CropCentre = 0.5f

/** A video put on a tape whole, ready, as a tape of one has it. */
fun wholeVideo(
  id: PartId,
  video: VideoRef,
  length: Duration,
  recordedAt: Instant? = null,
  ready: Boolean = true,
  displaySize: IntSize? = null,
): TapePart =
  TapePart(id, video, length, from = null, to = null, recordedAt = recordedAt, ready = ready, displaySize = displaySize)

sealed interface TrimResult {
  data class Trimmed(
    val part: TapePart,
  ) : TrimResult

  /** The video is shorter than [TapeLimits.ShortestPart], so there is nothing to cut. */
  data object VideoTooShort : TrimResult

  /** What is left is shorter than [TapeLimits.ShortestPart]. */
  data object PartTooShort : TrimResult
}

fun TapePart.withTrim(
  from: Duration?,
  to: Duration?,
): TrimResult {
  if (from == null && to == null) return TrimResult.Trimmed(copy(from = null, to = null))
  if (sourceLength < TapeLimits.ShortestPart) return TrimResult.VideoTooShort
  val start = from?.let(FrameGrid::snap)?.takeIf { it > Duration.ZERO }
  val end = to?.let(FrameGrid::snap)?.takeIf { sourceLength - it >= FrameGrid.Frame }
  val trimmed = copy(from = start, to = end)
  return if (trimmed.length < TapeLimits.ShortestPart) TrimResult.PartTooShort else TrimResult.Trimmed(trimmed)
}

/**
 * The part as it plays against a video that now measures [probed]. The stored trim is
 * not rewritten, so a video that grows back gets its trim back.
 */
fun TapePart.fitted(probed: Duration): TapePart {
  val fitted = copy(sourceLength = probed, to = to?.takeIf { it < probed })
  return if (fitted.length < TapeLimits.ShortestPart) fitted.copy(from = null, to = null) else fitted
}
