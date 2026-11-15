package com.pocketvcr.core.domain.tape

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.look.VhsLook
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Instant

@JvmInline
@Serializable
value class TapeId(
  val value: String,
)

/** A video the user has put on the shelf. */
@Immutable
data class Tape(
  val id: TapeId,
  /** The name the user gave it. A tape without one is known by its date. */
  val name: String?,
  val video: VideoRef,
  val duration: Duration,
  val addedAt: Instant,
  val sleeve: Sleeve,
  /** The day the video was recorded, null when it cannot be read. */
  val recordedAt: Instant? = null,
  /** Null until the player first loads the tape. */
  val look: VhsLook? = null,
  /** Null when the tape was never played. */
  val lastPlayedAt: Instant? = null,
  val sleeveStyle: SleeveStyle = SleeveStyle.Plain,
  /** At most [LabelSticker.MostOnATape], in the order they were stuck on. */
  val stickers: List<LabelSticker> = emptyList(),
) {
  /** The day the sleeve, the date order and the date stamp show: when it was recorded, or when it was added. */
  val shotAt: Instant
    get() = recordedAt ?: addedAt
}
