package com.pocketvcr.core.model.tape

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import kotlin.time.Instant

@Immutable
internal data class Tape(
  val id: TapeId,
  // A tape without one is known by its date.
  val name: String?,
  val parts: List<TapePart>,
  val frame: PictureRatio,
  val addedAt: Instant,
  val sleeve: Sleeve,
  // The day the first video was recorded, read when the tape was made. Null when it could not be read.
  val recordedAt: Instant? = null,
  // Null until the player first loads the tape.
  val look: VhsLook? = null,
  val lastPlayedAt: Instant? = null,
  val sleeveStyle: SleeveStyle = SleeveStyle.Plain,
  val case: TapeCase = TapeCase.Sleeve,
  // At most `LabelSticker.MostOnATape`, in the order they were stuck on.
  val stickers: List<LabelSticker> = emptyList(),
  val labelOrigin: LabelOrigin? = null,
  // `frame` stands in for a first video whose shape was not known when the tape was made, until it is read.
  val frameProvisional: Boolean = false,
) {
  init {
    require(parts.isNotEmpty()) { "A tape holds at least one video." }
  }

  /**
   * Gives the day the sleeve, the date order and the date stamp show: when it was recorded, or else when it
   * was added.
   */
  val shotAt: Instant
    get() = recordedAt ?: addedAt
}
