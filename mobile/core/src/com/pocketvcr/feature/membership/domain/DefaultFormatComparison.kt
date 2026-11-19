package com.pocketvcr.feature.membership.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.export.exportSource
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.store.ComparedFrames
import com.pocketvcr.core.domain.store.FormatComparison
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.platform.media.ExportPreviewer
import com.pocketvcr.core.platform.media.Thumbnail
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.tapeLabelMoment
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultFormatComparison(
  private val previewer: ExportPreviewer,
) : FormatComparison {
  override suspend fun compare(
    tape: Tape,
    format: TapeFormat,
  ): ComparedFrames? {
    val look = tape.look ?: VhsLook()
    val house = frame(tape, look.copy(format = TapeFormat.Vhs)) ?: return null
    val other = frame(tape, look.copy(format = format))
    if (other == null) {
      house.close()
      return null
    }
    return ComparedFrames(house.image, other.image) {
      house.close()
      other.close()
    }
  }

  private suspend fun frame(
    tape: Tape,
    look: VhsLook,
  ): Thumbnail? {
    val part = tape.parts.first()
    val outcome =
      previewer.frame(
        listOf(PartToPlay.original(part)),
        tape.frame,
        tape.exportSource(),
        look,
        OnScreenText.PlayAndCounter,
        watermark = false,
        part.tapeLabelMoment,
        SplitHeightPx,
      )
    return (outcome as? ThumbnailOutcome.Made)?.thumbnail
  }

  private companion object {
    const val SplitHeightPx = 480
  }
}
