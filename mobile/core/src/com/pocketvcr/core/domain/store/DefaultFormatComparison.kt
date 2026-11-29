package com.pocketvcr.core.domain.store

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.exportFrom
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.store.ComparedFrames
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.platform.media.ExportPreviewer
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoThumbnail
import com.pocketvcr.core.platform.media.pictures.tapeLabelMoment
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
  ): VideoThumbnail? {
    val part = tape.parts.first()
    val outcome =
      previewer.frame(
        listOf(PartToPlay.original(part)),
        tape.frame,
        tape.exportFrom(),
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
