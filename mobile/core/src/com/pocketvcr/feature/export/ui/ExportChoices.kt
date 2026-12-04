package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.membership.allows
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.tape.Tape
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Instant

internal enum class TextChoice { Off, PlayAndCounter, DateStamp }

/**
 * Returns the day shown for a video with no date of its own: the day the tape was added. Never the tape's own date,
 * which comes from the first video it was made with, and that video may be off the tape by now.
 */
private fun Tape.undatedStamp(): Instant = addedAt

internal fun TextChoice.toOnScreenText(tape: Tape): OnScreenText =
  when (this) {
    TextChoice.Off -> OnScreenText.Off
    TextChoice.PlayAndCounter -> OnScreenText.PlayAndCounter
    TextChoice.DateStamp -> OnScreenText.DateStamp(tape.undatedStamp())
  }

internal fun OnScreenText.toChoice(): TextChoice =
  when (this) {
    OnScreenText.Off -> TextChoice.Off
    OnScreenText.PlayAndCounter -> TextChoice.PlayAndCounter
    is OnScreenText.DateStamp -> TextChoice.DateStamp
  }

/**
 * [videos] of [of] are not gone, and [length] has each cut to its part.
 */
@Immutable
internal data class ExportContents(
  val videos: Int,
  val of: Int,
  val length: Duration,
) {
  val gone: Int
    get() = of - videos
}

@Immutable
internal data class OutputSize(
  val width: Int,
  val height: Int,
)

/**
 * Gives the copy's size in pixels: as tall as [quality], and as wide as [aspect] makes it, on a whole pair of pixels
 * as an encoder wants.
 */
internal fun outputSize(
  quality: ExportQuality,
  aspect: Float,
): OutputSize = OutputSize(width = (quality.heightPx * aspect / 2f).roundToInt() * 2, height = quality.heightPx)

/**
 * Holds what a guest tapped at a gate but could not have, one value for each gate that keeps one. Each is taken
 * if they then get the card.
 */
@Immutable
internal data class Wanted(
  val quality: ExportQuality? = null,
)

/**
 * Picks the largest quality [standing] allows at or under 1080p. 4K is never picked for a member: its copy is
 * about four times the size and slower to make, so it is theirs to choose.
 */
internal fun List<ExportQuality>.defaultFor(standing: Standing): ExportQuality? =
  lastOrNull { standing.allows(it) && it in ExportQuality.UpTo1080 } ?: lastOrNull(standing::allows)

@Immutable
internal data class ExportChoices(
  val shape: PictureShape,
  val quality: ExportQuality,
  val text: TextChoice,
  /**
   * Estimated size while the copy is made, then its actual size.
   */
  val bytes: Long?,
)

@Immutable
internal data class CopyOffer(
  val target: StoreTarget,
  val price: DisplayPrice?,
  /**
   * Own the Store says something else to a member.
   */
  val member: Boolean,
)
