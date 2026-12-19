package com.pocketvcr.core.domain.store

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportInputs
import com.pocketvcr.core.domain.tape.play.TapeAvailability
import com.pocketvcr.core.model.export.ExportFrom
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
  private val inputs: ExportInputs,
  private val availability: TapeAvailability,
) : FormatComparison {
  override suspend fun compare(
    tape: Tape,
    format: TapeFormat,
  ): ComparedFrames? {
    val look = tape.look ?: VhsLook()
    val part = tape.parts.first()
    val copyOnly = availability.lost(tape).copyOnly
    val from = tape.exportFrom(copyOnly)
    // A video that is gone is framed from its held copy.
    val laid = if (part.id in copyOnly) inputs.found(listOf(part), from) else listOf(PartToPlay.original(part))
    val house = frame(tape, laid, from, look.copy(format = TapeFormat.Vhs)) ?: return null
    val other = frame(tape, laid, from, look.copy(format = format))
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
    laid: List<PartToPlay>,
    from: ExportFrom,
    look: VhsLook,
  ): VideoThumbnail? {
    val outcome =
      previewer.frame(
        laid,
        tape.frame,
        from,
        look,
        OnScreenText.PlayAndCounter,
        watermark = false,
        tape.parts.first().tapeLabelMoment,
        SplitHeightPx,
      )
    return (outcome as? ThumbnailOutcome.Made)?.thumbnail
  }

  private companion object {
    const val SplitHeightPx = 480
  }
}
