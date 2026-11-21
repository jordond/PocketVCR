package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.export.ExportQuality
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.tape.Tape
import kotlin.time.Duration
import kotlin.time.Instant

/** The on-screen text choices of an export. */
internal enum class TextChoice { Off, PlayAndCounter, DateStamp }

/**
 * The day a video with no date of its own shows: the day the tape was added. It is never the
 * tape's own date, which is that of the first video it was made with, and that video may be
 * off the tape by now.
 */
internal fun Tape.undatedStamp(): Instant = addedAt

/** The videos a copy of a tape of several holds: [videos] of [of] that are not gone, and [length] with each cut to its part. */
@Immutable
internal data class Contents(
  val videos: Int,
  val of: Int,
  val length: Duration,
) {
  val gone: Int
    get() = of - videos
}

/** What the copy was asked for, which the progress and done steps list. */
@Immutable
internal data class Choices(
  val quality: ExportQuality,
  val text: TextChoice,
  /** The estimate while the copy is made, and the size it came out at once it is. */
  val bytes: Long?,
)

/** What the done step offers under the save buttons (screens.md section 9). */
@Immutable
internal data class CopyOffer(
  val target: StoreTarget,
  /** Null until the store has given one, and then the row has no price. */
  val price: DisplayPrice?,
  /** Own the Store says something else to a member. */
  val member: Boolean,
)
