package com.pocketvcr.core.domain.tape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

@JvmInline
@Serializable
value class TapeId(
  val value: String,
)

/** One or more videos the user has put on the shelf, played in order. */
@Immutable
data class Tape(
  val id: TapeId,
  /** The name the user gave it. A tape without one is known by its date. */
  val name: String?,
  /** In the order they play, and never empty. */
  val parts: List<TapePart>,
  /** The picture's shape, fixed when the tape is made. Other shapes are fitted inside it. */
  val frame: PictureRatio,
  val addedAt: Instant,
  val sleeve: Sleeve,
  /** The day the first video was recorded when the tape was made, null when it could not be read. */
  val recordedAt: Instant? = null,
  /** Null until the player first loads the tape. */
  val look: VhsLook? = null,
  /** Null when the tape was never played. */
  val lastPlayedAt: Instant? = null,
  val sleeveStyle: SleeveStyle = SleeveStyle.Plain,
  /** At most [LabelSticker.MostOnATape], in the order they were stuck on. */
  val stickers: List<LabelSticker> = emptyList(),
  /** What the picture on the label was taken from, null when it has not been made yet. */
  val labelSource: LabelSource? = null,
  /** [frame] stands in for a first video whose shape was not known when the tape was made, until it is read. */
  val frameProvisional: Boolean = false,
) {
  init {
    require(parts.isNotEmpty()) { "A tape holds at least one video." }
  }

  /** The day the sleeve, the date order and the date stamp show: when it was recorded, or when it was added. */
  val shotAt: Instant
    get() = recordedAt ?: addedAt
}

/** The shape a tape gets when its first video's is not known yet. */
val DefaultTapeFrame = PictureRatio(16, 9)

/** The shape of a picture of [size], or null when it has none. */
fun frameOf(size: IntSize?): PictureRatio? =
  size?.takeIf { it.width > 0 && it.height > 0 }?.let { PictureRatio(it.width, it.height) }

/** The video, and the point in it, that a tape's label picture was taken from, to the millisecond. */
data class LabelSource(
  val part: PartId,
  val from: Duration,
)

fun TapePart.asLabelSource(): LabelSource = LabelSource(id, (from ?: Duration.ZERO).inWholeMilliseconds.milliseconds)

/**
 * The label shows another video than the first, or an earlier start of it. A cut of the first
 * video's end alone does not count, and neither does a label with no picture yet.
 */
val Tape.labelOutdated: Boolean
  get() = labelSource?.let { it != parts.first().asLabelSource() } ?: false
