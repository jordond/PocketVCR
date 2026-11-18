package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.PartSource
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.platform.media.ExportPreviewer
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import dev.jordond.filmstrip.still.FrameRenderer
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.time.Duration

@ContributesBinding(AppScope::class)
@Inject
internal class FilmstripExportPreviewer(
  private val frames: FrameRenderer,
  private val layouts: ExportLayouts,
) : ExportPreviewer {
  override suspend fun frame(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: PartSource,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    at: Duration,
    heightPx: Int,
  ): ThumbnailOutcome =
    when (val laid = layouts.compose(parts, frame, from, look, text, watermark)) {
      is Laid.Composed -> frames.frame(laid.composition, at, heightPx).toThumbnailOutcome()
      is Laid.Failed -> ThumbnailOutcome.Failed(laid.error)
    }
}
