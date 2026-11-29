package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.tape.Tape
import kotlin.time.Duration
import kotlin.time.Instant

internal enum class TextChoice { Off, PlayAndCounter, DateStamp }

/**
 * The day a video with no date of its own shows: the day the tape was added. It is never the
 * tape's own date, which is that of the first video it was made with, and that video may be
 * off the tape by now.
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
internal data class ExportChoices(
  val quality: ExportQuality,
  val text: TextChoice,
  /**
   * The estimate while the copy is made, then the size it came out at.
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
